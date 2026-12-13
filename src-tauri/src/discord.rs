use crate::audio::AudioEngine;
use crate::connect::ConnectHandle;
use crate::models::{
    DiscordRpcSettings, DiscordRpcStatus, DiscordTrackMetaUpdate,
};
use crate::{library};
use parking_lot::Mutex;
use serde_json::{json, Value};
use std::collections::HashMap;
use std::io::{Read, Write};
#[cfg(unix)]
use std::os::unix::net::UnixStream;
use std::path::PathBuf;
use std::sync::Arc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use tauri::AppHandle;
use tokio::sync::Notify;

#[cfg(unix)]
struct DiscordIpcStream(UnixStream);

#[cfg(unix)]
impl DiscordIpcStream {
    fn connect(path: &str) -> std::io::Result<Self> {
        UnixStream::connect(path).map(Self)
    }

    fn set_read_timeout(&self, dur: Option<Duration>) -> std::io::Result<()> {
        self.0.set_read_timeout(dur)
    }

    fn set_write_timeout(&self, dur: Option<Duration>) -> std::io::Result<()> {
        self.0.set_write_timeout(dur)
    }
}

#[cfg(unix)]
impl Read for DiscordIpcStream {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        self.0.read(buf)
    }
}

#[cfg(unix)]
impl Write for DiscordIpcStream {
    fn write(&mut self, buf: &[u8]) -> std::io::Result<usize> {
        self.0.write(buf)
    }

    fn flush(&mut self) -> std::io::Result<()> {
        self.0.flush()
    }
}

#[cfg(windows)]
struct DiscordIpcStream(std::fs::File);

#[cfg(windows)]
impl DiscordIpcStream {
    fn connect(path: &str) -> std::io::Result<Self> {
        std::fs::OpenOptions::new()
            .read(true)
            .write(true)
            .open(path)
            .map(Self)
    }

    fn set_read_timeout(&self, _dur: Option<Duration>) -> std::io::Result<()> {
        Ok(())
    }

    fn set_write_timeout(&self, _dur: Option<Duration>) -> std::io::Result<()> {
        Ok(())
    }
}

#[cfg(windows)]
impl Read for DiscordIpcStream {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        self.0.read(buf)
    }
}

#[cfg(windows)]
impl Write for DiscordIpcStream {
    fn write(&mut self, buf: &[u8]) -> std::io::Result<usize> {
        self.0.write(buf)
    }

    fn flush(&mut self) -> std::io::Result<()> {
        self.0.flush()
    }
}

const OP_HANDSHAKE: u32 = 0;
const OP_FRAME: u32 = 1;

fn now_secs() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0)
}

fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

pub fn encode_ipc_frame(opcode: u32, payload: &str) -> Vec<u8> {
    let bytes = payload.as_bytes();
    let mut out = Vec::with_capacity(8 + bytes.len());
    out.extend_from_slice(&opcode.to_le_bytes());
    out.extend_from_slice(&(bytes.len() as u32).to_le_bytes());
    out.extend_from_slice(bytes);
    out
}

pub fn decode_ipc_header(header: [u8; 8]) -> (u32, usize) {
    let op = u32::from_le_bytes([header[0], header[1], header[2], header[3]]);
    let len = u32::from_le_bytes([header[4], header[5], header[6], header[7]]) as usize;
    (op, len)
}

fn clamp_discord_str(raw: &str, max_len: usize) -> Option<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }
    let mut s: String = trimmed.chars().take(max_len).collect();
    if s.chars().count() == 1 {
        s.push(' ');
    }
    Some(s)
}

fn extract_gdrive_file_id(url: &str) -> Option<String> {
    if let Some(pos) = url.find("drive.google.com/file/d/") {
        let rest = &url[pos + "drive.google.com/file/d/".len()..];
        let id: String = rest
            .chars()
            .take_while(|c| *c != '/' && *c != '?' && *c != '&')
            .collect();
        if !id.is_empty() {
            return Some(id);
        }
    }
    if url.contains("drive.google.com/") {
        if let Some(pos) = url.find("id=") {
            let rest = &url[pos + 3..];
            let id: String = rest
                .chars()
                .take_while(|c| *c != '&' && *c != '#')
                .collect();
            if !id.is_empty() {
                return Some(id);
            }
        }
    }
    None
}

pub fn normalize_discord_image_url(raw: &str) -> Option<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }
    if let Some(fid) = extract_gdrive_file_id(trimmed) {
        return Some(format!("https://lh3.googleusercontent.com/d/{}", fid));
    }
    if trimmed.starts_with("https://") || trimmed.starts_with("http://") {
        return Some(trimmed.chars().take(256).collect());
    }
    // Also allow Discord Developer Portal Art Asset keys ([A-Za-z0-9_-]+)
    if trimmed
        .chars()
        .all(|c| c.is_ascii_alphanumeric() || c == '_' || c == '-')
    {
        return Some(trimmed.chars().take(128).collect());
    }
    None
}

fn is_valid_http_url(raw: &str) -> bool {
    let t = raw.trim();
    t.starts_with("https://") || t.starts_with("http://")
}

#[derive(Debug, Clone, Default)]
pub struct DiscordActivitySource {
    pub playing: bool,
    pub paused: bool,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub format: String,
    pub sample_rate: Option<u32>,
    pub bit_depth: Option<u8>,
    pub position_ms: u64,
    pub duration_ms: u64,
    pub device_label: Option<String>,
    pub spotify_art_url: Option<String>,
    pub spotify_track_url: Option<String>,
}

fn format_short_spec(src: &DiscordActivitySource) -> Option<String> {
    let mut parts = Vec::new();
    let fmt = src.format.trim();
    if !fmt.is_empty() {
        parts.push(fmt.to_uppercase());
    }
    if let Some(bd) = src.bit_depth {
        if bd > 0 {
            parts.push(format!("{}-bit", bd));
        }
    }
    if let Some(sr) = src.sample_rate {
        if sr > 0 {
            if sr % 1000 == 0 {
                parts.push(format!("{}kHz", sr / 1000));
            } else {
                parts.push(format!("{:.1}kHz", sr as f64 / 1000.0));
            }
        }
    }
    if parts.is_empty() {
        None
    } else {
        Some(parts.join(" "))
    }
}

pub fn build_discord_activity_payload(
    cfg: &DiscordRpcSettings,
    src: &DiscordActivitySource,
    online_art_url: Option<&str>,
    now_unix_secs: i64,
) -> Value {
    let title = clamp_discord_str(&src.title, 128).unwrap_or_else(|| "Symphotific".to_string());

    let mut state_parts = Vec::new();
    if !src.artist.trim().is_empty() {
        state_parts.push(src.artist.trim().to_string());
    }
    if cfg.show_audio_spec {
        if let Some(spec) = format_short_spec(src) {
            state_parts.push(spec);
        }
    }
    if let Some(ref dev) = src.device_label {
        if !dev.trim().is_empty() {
            state_parts.push(format!("on {}", dev.trim()));
        }
    }
    let state_line = if state_parts.is_empty() {
        if src.paused {
            "Paused in Symphotific".to_string()
        } else {
            "Symphotific Hi-Res Player".to_string()
        }
    } else {
        clamp_discord_str(&state_parts.join(" • "), 128)
            .unwrap_or_else(|| "Symphotific".to_string())
    };

    let banner = normalize_discord_image_url(&cfg.custom_banner_url);
    let art = online_art_url
        .and_then(normalize_discord_image_url)
        .or_else(|| src.spotify_art_url.as_deref().and_then(normalize_discord_image_url));
    let small_custom = normalize_discord_image_url(&cfg.small_image_url);

    let (large_image, large_text_raw, small_image, small_text_raw) = match cfg.banner_mode.as_str() {
        "custom-banner" => (
            banner.clone(),
            if !cfg.custom_banner_text.trim().is_empty() {
                Some(cfg.custom_banner_text.trim().to_string())
            } else if !src.album.trim().is_empty() {
                Some(src.album.trim().to_string())
            } else {
                Some("Symphotific".to_string())
            },
            small_custom.clone(),
            if !cfg.small_image_text.trim().is_empty() {
                Some(cfg.small_image_text.trim().to_string())
            } else {
                format_short_spec(src)
            },
        ),
        "custom-banner-with-art-badge" => (
            banner.clone(),
            if !cfg.custom_banner_text.trim().is_empty() {
                Some(cfg.custom_banner_text.trim().to_string())
            } else if !src.album.trim().is_empty() {
                Some(src.album.trim().to_string())
            } else {
                Some("Symphotific".to_string())
            },
            art.clone().or_else(|| small_custom.clone()),
            if art.is_some() && !src.album.trim().is_empty() {
                Some(src.album.trim().to_string())
            } else if !cfg.small_image_text.trim().is_empty() {
                Some(cfg.small_image_text.trim().to_string())
            } else {
                format_short_spec(src)
            },
        ),
        _ => {
            // "album-art-or-banner"
            let primary = art.clone().or_else(|| banner.clone());
            let using_art = art.is_some();
            let secondary = if using_art {
                banner.clone().or_else(|| small_custom.clone())
            } else {
                small_custom.clone()
            };
            let primary_txt = if using_art {
                if !src.album.trim().is_empty() {
                    Some(src.album.trim().to_string())
                } else if !cfg.custom_banner_text.trim().is_empty() {
                    Some(cfg.custom_banner_text.trim().to_string())
                } else {
                    Some("Symphotific".to_string())
                }
            } else if !cfg.custom_banner_text.trim().is_empty() {
                Some(cfg.custom_banner_text.trim().to_string())
            } else {
                Some("Symphotific".to_string())
            };
            let secondary_txt = if using_art && banner.is_some() {
                if !cfg.custom_banner_text.trim().is_empty() {
                    Some(cfg.custom_banner_text.trim().to_string())
                } else {
                    Some("Symphotific".to_string())
                }
            } else if !cfg.small_image_text.trim().is_empty() {
                Some(cfg.small_image_text.trim().to_string())
            } else {
                format_short_spec(src)
            };
            (primary, primary_txt, secondary, secondary_txt)
        }
    };

    let mut assets = serde_json::Map::new();
    if let Some(li) = large_image {
        assets.insert("large_image".to_string(), json!(li));
        if let Some(lt) = large_text_raw.as_deref().and_then(|s| clamp_discord_str(s, 128)) {
            assets.insert("large_text".to_string(), json!(lt));
        }
    }
    if let Some(si) = small_image {
        assets.insert("small_image".to_string(), json!(si));
        if let Some(st) = small_text_raw.as_deref().and_then(|s| clamp_discord_str(s, 128)) {
            assets.insert("small_text".to_string(), json!(st));
        }
    }

    let mut buttons = Vec::new();
    if !cfg.button1_label.trim().is_empty() && is_valid_http_url(&cfg.button1_url) {
        if let Some(lbl) = clamp_discord_str(&cfg.button1_label, 32) {
            buttons.push(json!({
                "label": lbl,
                "url": cfg.button1_url.trim(),
            }));
        }
    } else if let Some(ref sp_url) = src.spotify_track_url {
        if is_valid_http_url(sp_url) {
            buttons.push(json!({
                "label": "Listen on Spotify",
                "url": sp_url.trim(),
            }));
        }
    }

    if buttons.len() < 2 && !cfg.button2_label.trim().is_empty() && is_valid_http_url(&cfg.button2_url) {
        if let Some(lbl) = clamp_discord_str(&cfg.button2_label, 32) {
            buttons.push(json!({
                "label": lbl,
                "url": cfg.button2_url.trim(),
            }));
        }
    }

    let mut activity = serde_json::Map::new();
    activity.insert("type".to_string(), json!(2)); // Listening
    activity.insert("status_display_type".to_string(), json!(1));
    activity.insert("details".to_string(), json!(title));
    activity.insert("state".to_string(), json!(state_line));

    if cfg.show_timestamps && src.playing && src.duration_ms > 0 {
        let pos_s = (src.position_ms / 1000) as i64;
        let dur_s = (src.duration_ms / 1000) as i64;
        let start = now_unix_secs.saturating_sub(pos_s);
        let end = start.saturating_add(dur_s.max(1));
        activity.insert(
            "timestamps".to_string(),
            json!({
                "start": start,
                "end": end,
            }),
        );
    }

    if !assets.is_empty() {
        activity.insert("assets".to_string(), Value::Object(assets));
    }
    if !buttons.is_empty() {
        activity.insert("buttons".to_string(), Value::Array(buttons));
    }

    Value::Object(activity)
}

fn find_discord_ipc_sockets() -> Vec<String> {
    #[cfg(windows)]
    {
        return (0..10)
            .map(|i| format!(r"\\.\pipe\discord-ipc-{}", i))
            .collect();
    }

    #[cfg(unix)]
    {
        let mut dirs: Vec<PathBuf> = Vec::new();
        for var in ["XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"] {
            if let Ok(val) = std::env::var(var) {
                let base = PathBuf::from(val);
                if !dirs.contains(&base) {
                    dirs.push(base.clone());
                }
                if var == "XDG_RUNTIME_DIR" {
                    dirs.push(base.join("app/com.discordapp.Discord"));
                    dirs.push(base.join("app/dev.vencord.Vesktop"));
                    dirs.push(base.join("snap.discord"));
                }
            }
        }
        let tmp = PathBuf::from("/tmp");
        if !dirs.contains(&tmp) {
            dirs.push(tmp);
        }

        let mut sockets = Vec::new();
        for dir in dirs {
            for i in 0..10 {
                let candidate = dir.join(format!("discord-ipc-{}", i));
                if candidate.exists() {
                    let s = candidate.to_string_lossy().to_string();
                    if !sockets.contains(&s) {
                        sockets.push(s);
                    }
                }
            }
        }
        sockets
    }
}

struct DiscordIpcConn {
    stream: DiscordIpcStream,
    socket_path: String,
    client_id: String,
}

impl DiscordIpcConn {
    fn connect(client_id: &str) -> Result<Self, String> {
        let cid = client_id.trim();
        if cid.is_empty() {
            return Err("Enter your Discord Application Client ID first.".to_string());
        }
        let sockets = find_discord_ipc_sockets();
        if sockets.is_empty() {
            return Err("Discord desktop client IPC socket not found (is Discord open?).".to_string());
        }

        let mut last_err = String::new();
        for sock_path in sockets {
            match DiscordIpcStream::connect(&sock_path) {
                Ok(mut stream) => {
                    let _ = stream.set_read_timeout(Some(Duration::from_secs(2)));
                    let _ = stream.set_write_timeout(Some(Duration::from_secs(2)));
                    let handshake = json!({
                        "v": 1,
                        "client_id": cid,
                    })
                    .to_string();
                    let frame = encode_ipc_frame(OP_HANDSHAKE, &handshake);
                    if let Err(e) = stream.write_all(&frame) {
                        last_err = format!("IPC write failed: {}", e);
                        continue;
                    }
                    let _ = stream.flush();
                    match read_ipc_response(&mut stream) {
                        Ok(val) => {
                            if let Some(err_msg) = val
                                .get("data")
                                .and_then(|d| d.get("message"))
                                .and_then(|m| m.as_str())
                            {
                                last_err = format!("Discord rejected handshake: {}", err_msg);
                                continue;
                            }
                            return Ok(Self {
                                stream,
                                socket_path: sock_path,
                                client_id: cid.to_string(),
                            });
                        }
                        Err(e) => {
                            last_err = e;
                        }
                    }
                }
                Err(e) => {
                    last_err = format!("{}: {}", sock_path, e);
                }
            }
        }

        Err(if last_err.is_empty() {
            "Could not connect to Discord IPC.".to_string()
        } else {
            last_err
        })
    }

    fn send_set_activity(&mut self, activity: Option<Value>, nonce: u64) -> Result<(), String> {
        let payload = json!({
            "cmd": "SET_ACTIVITY",
            "args": {
                "pid": std::process::id(),
                "activity": activity,
            },
            "nonce": format!("symphotific-{}", nonce),
        })
        .to_string();
        let frame = encode_ipc_frame(OP_FRAME, &payload);
        self.stream
            .write_all(&frame)
            .map_err(|e| format!("Discord IPC write error: {}", e))?;
        let _ = self.stream.flush();
        let resp = read_ipc_response(&mut self.stream)?;
        if resp.get("evt").and_then(|e| e.as_str()) == Some("ERROR") {
            let msg = resp
                .get("data")
                .and_then(|d| d.get("message"))
                .and_then(|m| m.as_str())
                .unwrap_or("Unknown Discord RPC error");
            return Err(msg.to_string());
        }
        Ok(())
    }
}

fn read_ipc_response<R: Read>(stream: &mut R) -> Result<Value, String> {
    let mut header = [0u8; 8];
    stream
        .read_exact(&mut header)
        .map_err(|e| format!("Discord IPC read timeout/error: {}", e))?;
    let (_op, len) = decode_ipc_header(header);
    if len == 0 || len > 1_048_576 {
        return Err(format!("Unexpected Discord IPC payload length: {}", len));
    }
    let mut body = vec![0u8; len];
    stream
        .read_exact(&mut body)
        .map_err(|e| format!("Discord IPC body read error: {}", e))?;
    serde_json::from_slice(&body).map_err(|e| format!("Invalid Discord IPC JSON: {}", e))
}

async fn lookup_itunes_artwork(title: &str, artist: &str) -> Option<String> {
    let t = title.trim();
    if t.is_empty() {
        return None;
    }
    let q = if !artist.trim().is_empty() && artist.trim() != "Google Drive" && artist.trim() != "Unknown Artist" {
        format!("{} {}", artist.trim(), t)
    } else {
        t.to_string()
    };
    let client = reqwest::Client::builder()
        .user_agent("Symphotific/0.4.10 (https://github.com/fewergvg/Symphotific)")
        .timeout(Duration::from_secs(5))
        .build()
        .ok()?;
    let resp = client
        .get("https://itunes.apple.com/search")
        .query(&[("term", q.as_str()), ("entity", "song"), ("limit", "3")])
        .send()
        .await
        .ok()?;
    if !resp.status().is_success() {
        return None;
    }
    let val: Value = resp.json().await.ok()?;
    let art = val
        .get("results")
        .and_then(|r| r.as_array())
        .and_then(|arr| arr.first())
        .and_then(|item| item.get("artworkUrl100"))
        .and_then(|u| u.as_str())?;
    Some(
        art.replace("100x100bb", "600x600bb")
            .replace("http://", "https://"),
    )
}

pub struct DiscordRpcHandle {
    track_meta: Mutex<DiscordTrackMetaUpdate>,
    status: Mutex<DiscordRpcStatus>,
    art_cache: Mutex<HashMap<String, Option<String>>>,
    conn: Mutex<Option<DiscordIpcConn>>,
    notify: Notify,
}

impl DiscordRpcHandle {
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            track_meta: Mutex::new(DiscordTrackMetaUpdate::default()),
            status: Mutex::new(DiscordRpcStatus {
                connected: false,
                socket_path: None,
                active_summary: "Idle".to_string(),
                last_error: None,
            }),
            art_cache: Mutex::new(HashMap::new()),
            conn: Mutex::new(None),
            notify: Notify::new(),
        })
    }

    pub fn update_track_meta(&self, meta: DiscordTrackMetaUpdate) {
        *self.track_meta.lock() = meta;
        self.notify.notify_one();
    }

    pub fn trigger_refresh(&self) {
        self.notify.notify_one();
    }

    pub fn get_status(&self) -> DiscordRpcStatus {
        self.status.lock().clone()
    }

    fn resolve_source(
        &self,
        cfg: &DiscordRpcSettings,
        audio: &AudioEngine,
        connect: &ConnectHandle,
    ) -> Option<DiscordActivitySource> {
        let pb = audio.state.lock().clone();
        let meta = self.track_meta.lock().clone();

        let local_playing = pb.playing && !pb.paused;
        let local_paused = pb.paused && audio.has_loaded_track();

        if local_playing || (cfg.show_paused && local_paused) {
            let fallback_title = pb
                .current_path
                .as_deref()
                .and_then(|p| std::path::Path::new(p).file_stem())
                .map(|s| s.to_string_lossy().to_string())
                .unwrap_or_default();
            let title = if !meta.title.trim().is_empty() {
                meta.title
            } else {
                fallback_title
            };
            if !title.trim().is_empty() {
                return Some(DiscordActivitySource {
                    playing: local_playing,
                    paused: !local_playing,
                    title,
                    artist: meta.artist,
                    album: meta.album,
                    format: if !meta.format.is_empty() {
                        meta.format
                    } else {
                        pb.signal_path.source_format.unwrap_or_default()
                    },
                    sample_rate: meta.sample_rate.or(pb.signal_path.source_sample_rate),
                    bit_depth: meta.bit_depth.or(pb.signal_path.source_bit_depth),
                    position_ms: pb.position_ms,
                    duration_ms: pb.duration_ms,
                    device_label: None,
                    spotify_art_url: meta.spotify_art_url,
                    spotify_track_url: meta.spotify_track_url,
                });
            }
        }

        if cfg.show_remote_devices {
            let cs = connect.get_state_payload(audio);
            let now = now_ms();
            if let Some(remote) = cs
                .devices
                .into_iter()
                .find(|d| d.playing && !d.track_title.trim().is_empty() && now - d.updated_at_ms <= 60_000)
            {
                let elapsed = (now - remote.updated_at_ms).max(0) as u64;
                let est_pos = if remote.duration_ms > 0 {
                    remote.position_ms.saturating_add(elapsed).min(remote.duration_ms)
                } else {
                    remote.position_ms
                };
                return Some(DiscordActivitySource {
                    playing: true,
                    paused: false,
                    title: remote.track_title,
                    artist: remote.track_artist,
                    album: remote.track_album,
                    format: remote.format,
                    sample_rate: remote.sample_rate,
                    bit_depth: remote.bit_depth,
                    position_ms: est_pos,
                    duration_ms: remote.duration_ms,
                    device_label: Some(remote.device_name),
                    spotify_art_url: None,
                    spotify_track_url: None,
                });
            }
        }

        None
    }

    async fn resolve_art_for_source(&self, cfg: &DiscordRpcSettings, src: &DiscordActivitySource) -> Option<String> {
        if let Some(ref sp) = src.spotify_art_url {
            if let Some(norm) = normalize_discord_image_url(sp) {
                return Some(norm);
            }
        }
        if cfg.banner_mode == "custom-banner" {
            return None;
        }
        let key = format!("{}::{}", src.artist.trim().to_lowercase(), src.title.trim().to_lowercase());
        if key == "::" {
            return None;
        }
        if let Some(cached) = self.art_cache.lock().get(&key).cloned() {
            return cached;
        }
        let fetched = lookup_itunes_artwork(&src.title, &src.artist).await;
        let mut cache = self.art_cache.lock();
        if cache.len() > 250 {
            cache.clear();
        }
        cache.insert(key, fetched.clone());
        fetched
    }

    pub async fn test_connection(&self, client_id_override: Option<String>) -> Result<DiscordRpcStatus, String> {
        let cfg = library::load_app_settings().discord;
        let cid = client_id_override
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty())
            .unwrap_or_else(|| cfg.client_id.trim().to_string());

        let res = tokio::task::spawn_blocking(move || -> Result<(DiscordIpcConn, String), String> {
            let mut conn = DiscordIpcConn::connect(&cid)?;
            let sock = conn.socket_path.clone();
            let preview_src = DiscordActivitySource {
                playing: true,
                paused: false,
                title: "Symphotific Connected".to_string(),
                artist: "Hi-Res Audio & Custom Banner".to_string(),
                album: "Discord Rich Presence Ready".to_string(),
                format: "FLAC".to_string(),
                sample_rate: Some(96_000),
                bit_depth: Some(24),
                position_ms: 0,
                duration_ms: 0,
                ..Default::default()
            };
            let act = build_discord_activity_payload(&cfg, &preview_src, None, now_secs());
            conn.send_set_activity(Some(act), 1)?;
            Ok((conn, sock))
        })
        .await
        .map_err(|e| e.to_string())?;

        match res {
            Ok((conn, sock)) => {
                *self.conn.lock() = Some(conn);
                let next_st = DiscordRpcStatus {
                    connected: true,
                    socket_path: Some(sock),
                    active_summary: "Connected to Discord".to_string(),
                    last_error: None,
                };
                *self.status.lock() = next_st.clone();
                self.notify.notify_one();
                Ok(next_st)
            }
            Err(e) => {
                *self.conn.lock() = None;
                let next_st = DiscordRpcStatus {
                    connected: false,
                    socket_path: None,
                    active_summary: "Disconnected".to_string(),
                    last_error: Some(e.clone()),
                };
                *self.status.lock() = next_st;
                Err(e)
            }
        }
    }

    pub fn shutdown(&self) {
        let mut guard = self.conn.lock();
        if let Some(mut conn) = guard.take() {
            let _ = conn.send_set_activity(None, 999_999);
        }
    }

    pub fn start(self: &Arc<Self>, audio: Arc<AudioEngine>, connect: Arc<ConnectHandle>, _app: AppHandle) {
        let rpc = Arc::clone(self);
        tauri::async_runtime::spawn(async move {
            let mut nonce: u64 = 10;
            let mut last_sent_sig = String::new();
            let mut last_start_ts: i64 = 0;

            loop {
                let settings = library::load_app_settings();
                let cfg = settings.discord.clone();

                if !cfg.enabled || cfg.client_id.trim().is_empty() {
                    let had_conn = rpc.conn.lock().is_some();
                    if had_conn {
                        let old_conn = rpc.conn.lock().take();
                        if let Some(mut c) = old_conn {
                            let _ = tokio::task::spawn_blocking(move || {
                                let _ = c.send_set_activity(None, 999);
                            })
                            .await;
                        }
                    }
                    last_sent_sig.clear();
                    *rpc.status.lock() = DiscordRpcStatus {
                        connected: false,
                        socket_path: None,
                        active_summary: if !cfg.enabled {
                            "Disabled".to_string()
                        } else {
                            "Set Discord Application ID in Settings".to_string()
                        },
                        last_error: None,
                    };
                } else {
                    let src_opt = rpc.resolve_source(&cfg, &audio, &connect);
                    match src_opt {
                        None => {
                            let had_activity = !last_sent_sig.is_empty();
                            if had_activity {
                                let mut taken = rpc.conn.lock().take();
                                if let Some(mut c) = taken.take() {
                                    nonce = nonce.wrapping_add(1);
                                    let clear_res = tokio::task::spawn_blocking(move || {
                                        let r = c.send_set_activity(None, nonce);
                                        (c, r)
                                    })
                                    .await;
                                    if let Ok((c, Ok(()))) = clear_res {
                                        *rpc.conn.lock() = Some(c);
                                    }
                                }
                                last_sent_sig.clear();
                            }
                            let sock = rpc.conn.lock().as_ref().map(|c| c.socket_path.clone());
                            *rpc.status.lock() = DiscordRpcStatus {
                                connected: sock.is_some(),
                                socket_path: sock,
                                active_summary: "Idle — waiting for playback".to_string(),
                                last_error: None,
                            };
                        }
                        Some(src) => {
                            let online_art = rpc.resolve_art_for_source(&cfg, &src).await;
                            let now = now_secs();
                            let act = build_discord_activity_payload(&cfg, &src, online_art.as_deref(), now);

                            let cur_start = act
                                .get("timestamps")
                                .and_then(|t| t.get("start"))
                                .and_then(|v| v.as_i64())
                                .unwrap_or(0);
                            let mut no_ts_act = act.clone();
                            if let Some(obj) = no_ts_act.as_object_mut() {
                                obj.remove("timestamps");
                            }
                            let sig = format!("{}|{}", cfg.client_id.trim(), no_ts_act);
                            let ts_drifted = (cur_start - last_start_ts).abs() >= 4;

                            if sig != last_sent_sig || ts_drifted {
                                let existing_conn = rpc.conn.lock().take();
                                let cid_clone = cfg.client_id.trim().to_string();
                                nonce = nonce.wrapping_add(1);
                                let send_res = tokio::task::spawn_blocking(move || -> Result<DiscordIpcConn, String> {
                                    let mut conn = match existing_conn {
                                        Some(c) if c.client_id == cid_clone => c,
                                        _ => DiscordIpcConn::connect(&cid_clone)?,
                                    };
                                    if let Err(_e) = conn.send_set_activity(Some(act.clone()), nonce) {
                                        // Reconnect once if Discord restarted
                                        let mut fresh = DiscordIpcConn::connect(&cid_clone)?;
                                        fresh.send_set_activity(Some(act), nonce)?;
                                        return Ok(fresh);
                                    }
                                    Ok(conn)
                                })
                                .await
                                .map_err(|e| e.to_string())
                                .and_then(|r| r);

                                match send_res {
                                    Ok(c) => {
                                        let sock = c.socket_path.clone();
                                        *rpc.conn.lock() = Some(c);
                                        last_sent_sig = sig;
                                        last_start_ts = cur_start;
                                        *rpc.status.lock() = DiscordRpcStatus {
                                            connected: true,
                                            socket_path: Some(sock),
                                            active_summary: format!(
                                                "{}: {}{}",
                                                if src.playing { "Playing" } else { "Paused" },
                                                src.title,
                                                src.device_label
                                                    .as_deref()
                                                    .map(|d| format!(" (on {})", d))
                                                    .unwrap_or_default()
                                            ),
                                            last_error: None,
                                        };
                                    }
                                    Err(e) => {
                                        last_sent_sig.clear();
                                        *rpc.status.lock() = DiscordRpcStatus {
                                            connected: false,
                                            socket_path: None,
                                            active_summary: "Discord not connected".to_string(),
                                            last_error: Some(e),
                                        };
                                    }
                                }
                            }
                        }
                    }
                }

                let _ = tokio::time::timeout(Duration::from_secs(2), rpc.notify.notified()).await;
            }
        });
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn encodes_and_decodes_discord_ipc_frame() {
        let frame = encode_ipc_frame(OP_FRAME, r#"{"cmd":"SET_ACTIVITY"}"#);
        let header: [u8; 8] = frame[..8].try_into().unwrap();
        let (op, len) = decode_ipc_header(header);
        assert_eq!(op, OP_FRAME);
        assert_eq!(len, frame.len() - 8);
        assert_eq!(
            std::str::from_utf8(&frame[8..]).unwrap(),
            r#"{"cmd":"SET_ACTIVITY"}"#
        );
    }

    #[test]
    fn normalizes_google_drive_and_https_banner_urls() {
        assert_eq!(
            normalize_discord_image_url("https://drive.google.com/file/d/1AbCdEfGhIjK/view?usp=sharing").as_deref(),
            Some("https://lh3.googleusercontent.com/d/1AbCdEfGhIjK")
        );
        assert_eq!(
            normalize_discord_image_url("https://drive.google.com/open?id=9ZyX_123").as_deref(),
            Some("https://lh3.googleusercontent.com/d/9ZyX_123")
        );
        assert_eq!(
            normalize_discord_image_url("https://cdn.example.com/banner.gif").as_deref(),
            Some("https://cdn.example.com/banner.gif")
        );
        assert_eq!(
            normalize_discord_image_url("custom_asset_key").as_deref(),
            Some("custom_asset_key")
        );
    }

    #[test]
    fn builds_listening_activity_with_custom_banner_modes_and_buttons() {
        let cfg = DiscordRpcSettings {
            enabled: true,
            client_id: "1234567890".to_string(),
            banner_mode: "custom-banner-with-art-badge".to_string(),
            custom_banner_url: "https://cdn.example.com/my-banner.gif".to_string(),
            custom_banner_text: "fewergvg Deck".to_string(),
            button1_label: "My Profile".to_string(),
            button1_url: "https://example.com".to_string(),
            button2_label: "Symphotific".to_string(),
            button2_url: "https://github.com/fewergvg/Symphotific".to_string(),
            ..Default::default()
        };
        let src = DiscordActivitySource {
            playing: true,
            paused: false,
            title: "Be Alright".to_string(),
            artist: "Dean Lewis".to_string(),
            album: "A Place We Knew".to_string(),
            format: "FLAC".to_string(),
            sample_rate: Some(96_000),
            bit_depth: Some(24),
            position_ms: 30_000,
            duration_ms: 210_000,
            device_label: None,
            spotify_art_url: Some("https://i.scdn.co/image/art123".to_string()),
            spotify_track_url: Some("https://open.spotify.com/track/xyz".to_string()),
        };

        let payload = build_discord_activity_payload(&cfg, &src, None, 1_700_000_100);
        assert_eq!(payload["type"], 2);
        assert_eq!(payload["details"], "Be Alright");
        assert_eq!(payload["state"], "Dean Lewis • FLAC 24-bit 96kHz");
        assert_eq!(payload["timestamps"]["start"], 1_700_000_070);
        assert_eq!(payload["timestamps"]["end"], 1_700_000_280);
        assert_eq!(payload["assets"]["large_image"], "https://cdn.example.com/my-banner.gif");
        assert_eq!(payload["assets"]["large_text"], "fewergvg Deck");
        assert_eq!(payload["assets"]["small_image"], "https://i.scdn.co/image/art123");
        assert_eq!(payload["assets"]["small_text"], "A Place We Knew");
        assert_eq!(payload["buttons"][0]["label"], "My Profile");
        assert_eq!(payload["buttons"][1]["label"], "Symphotific");
    }
}
