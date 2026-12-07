use crate::audio::AudioEngine;
use crate::gdrive;
use crate::library;
use crate::models::{
    ConnectCommand, ConnectStatePayload, DevicePlaybackSnapshot, LocalTrackMetaUpdate,
};
use parking_lot::Mutex;
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};
use std::net::{SocketAddr, UdpSocket};
#[cfg(target_os = "linux")]
use std::process::Command;
use std::sync::Arc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use tauri::{AppHandle, Emitter};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};
use tokio::sync::Mutex as AsyncMutex;

const CONNECT_STATE_FILE_NAME: &str = "symphotific-connect-state.json";
const DEFAULT_LAN_PORT: u16 = 17892;
const COMMAND_TTL_MS: i64 = 60_000;
const DEVICE_TTL_MS: i64 = 30 * 60 * 1000;

fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

fn hex_random(byte_len: usize) -> String {
    gdrive::random_bytes(byte_len)
        .into_iter()
        .map(|b| format!("{:02x}", b))
        .collect()
}

fn detect_default_device_name() -> String {
    let os_label = crate::platform::current_os_display_name();
    if let Some(host) = crate::platform::detect_hostname() {
        return format!("{} ({})", host, os_label);
    }
    format!("{} Desktop", os_label)
}

pub fn ensure_connect_identity() -> crate::models::ConnectSettings {
    let mut settings = library::load_app_settings();
    let mut changed = false;
    if settings.connect.device_id.trim().is_empty() {
        let prefix = match crate::platform::current_os_id() {
            "macos" => "mac",
            "windows" => "win",
            _ => "lin",
        };
        settings.connect.device_id = format!("{}-{}", prefix, hex_random(8));
        changed = true;
    }
    if settings.connect.device_name.trim().is_empty() {
        settings.connect.device_name = detect_default_device_name();
        changed = true;
    }
    if settings.connect.token.trim().is_empty() {
        settings.connect.token = hex_random(16);
        changed = true;
    }
    if settings.connect.lan_port == 0 {
        settings.connect.lan_port = DEFAULT_LAN_PORT;
        changed = true;
    }
    if changed {
        let _ = library::save_app_settings(&settings);
    }
    settings.connect
}

pub fn discover_lan_ipv4s() -> Vec<String> {
    let mut ips: Vec<String> = Vec::new();
    let mut push_ip = |ip: String| {
        let trimmed = ip.trim().to_string();
        if !trimmed.is_empty()
            && !trimmed.starts_with("127.")
            && !trimmed.starts_with("169.254.")
            && !ips.contains(&trimmed)
        {
            ips.push(trimmed);
        }
    };

    if let Ok(sock) = UdpSocket::bind("0.0.0.0:0") {
        if sock.connect("1.1.1.1:80").is_ok() {
            if let Ok(local) = sock.local_addr() {
                let ip = local.ip();
                if ip.is_ipv4() {
                    push_ip(ip.to_string());
                }
            }
        }
    }

    #[cfg(target_os = "linux")]
    if let Ok(out) = Command::new("ip")
        .args(["-4", "-o", "addr", "show", "scope", "global"])
        .output()
    {
        if out.status.success() {
            let stdout = String::from_utf8_lossy(&out.stdout);
            for line in stdout.lines() {
                if let Some(inet_pos) = line.find("inet ") {
                    let rest = &line[inet_pos + 5..];
                    if let Some(ip_cidr) = rest.split_whitespace().next() {
                        if let Some(ip) = ip_cidr.split('/').next() {
                            push_ip(ip.to_string());
                        }
                    }
                }
            }
        }
    }

    ips
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct ConnectCloudDoc {
    pub version: u32,
    pub updated_at_ms: i64,
    pub devices: Vec<DevicePlaybackSnapshot>,
    pub commands: Vec<ConnectCommand>,
}

pub fn merge_connect_doc(
    existing: Option<ConnectCloudDoc>,
    local_snapshot: &DevicePlaybackSnapshot,
    newly_executed_ids: &HashSet<String>,
    new_outgoing_commands: &[ConnectCommand],
    now: i64,
) -> (ConnectCloudDoc, Vec<ConnectCommand>, Vec<DevicePlaybackSnapshot>) {
    let prev = existing.unwrap_or_default();

    let mut device_map: HashMap<String, DevicePlaybackSnapshot> = HashMap::new();
    for dev in prev.devices {
        if dev.device_id.trim().is_empty() || dev.device_id == local_snapshot.device_id {
            continue;
        }
        if now.saturating_sub(dev.updated_at_ms) <= DEVICE_TTL_MS {
            device_map.insert(dev.device_id.clone(), dev);
        }
    }
    device_map.insert(local_snapshot.device_id.clone(), local_snapshot.clone());

    let mut remote_devices: Vec<DevicePlaybackSnapshot> = device_map
        .values()
        .filter(|d| d.device_id != local_snapshot.device_id)
        .cloned()
        .collect();
    remote_devices.sort_by(|a, b| b.updated_at_ms.cmp(&a.updated_at_ms));

    let mut all_devices: Vec<DevicePlaybackSnapshot> = device_map.into_values().collect();
    all_devices.sort_by(|a, b| a.device_id.cmp(&b.device_id));

    let mut pending_for_local = Vec::new();
    let mut kept_commands = Vec::new();
    let mut seen_cmd_ids = HashSet::new();

    for cmd in prev.commands.into_iter().chain(new_outgoing_commands.iter().cloned()) {
        if cmd.id.trim().is_empty() || !seen_cmd_ids.insert(cmd.id.clone()) {
            continue;
        }
        if now.saturating_sub(cmd.created_at_ms) > COMMAND_TTL_MS {
            continue;
        }
        if newly_executed_ids.contains(&cmd.id) {
            continue;
        }
        if cmd.target_device_id == local_snapshot.device_id {
            pending_for_local.push(cmd);
        } else {
            kept_commands.push(cmd);
        }
    }

    let doc = ConnectCloudDoc {
        version: 1,
        updated_at_ms: now,
        devices: all_devices,
        commands: kept_commands,
    };
    (doc, pending_for_local, remote_devices)
}

pub fn verify_connect_token(expected: &str, headers: &HashMap<String, String>) -> bool {
    let exp = expected.trim();
    if exp.is_empty() {
        return false;
    }
    headers
        .get("x-symphotific-token")
        .map(|v| v.trim() == exp)
        .unwrap_or(false)
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct RemoteCommandBody {
    action: String,
    #[serde(default)]
    value: Option<f64>,
}

pub struct ConnectHandle {
    local_meta: Mutex<LocalTrackMetaUpdate>,
    remote_devices: Mutex<Vec<DevicePlaybackSnapshot>>,
    lan_urls: Mutex<Vec<String>>,
    executed_cmd_ids: Mutex<HashSet<String>>,
    cloud_file_id: Mutex<Option<String>>,
    cloud_sync_lock: AsyncMutex<()>,
}

impl ConnectHandle {
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            local_meta: Mutex::new(LocalTrackMetaUpdate::default()),
            remote_devices: Mutex::new(Vec::new()),
            lan_urls: Mutex::new(Vec::new()),
            executed_cmd_ids: Mutex::new(HashSet::new()),
            cloud_file_id: Mutex::new(None),
            cloud_sync_lock: AsyncMutex::new(()),
        })
    }

    pub fn update_local_meta(&self, meta: LocalTrackMetaUpdate) {
        *self.local_meta.lock() = meta;
    }

    pub fn build_local_snapshot(&self, audio: &AudioEngine) -> DevicePlaybackSnapshot {
        let cfg = ensure_connect_identity();
        let pb = audio.state.lock().clone();
        let meta = self.local_meta.lock().clone();
        let urls = self.lan_urls.lock().clone();

        let track_title = if !meta.title.trim().is_empty() {
            meta.title
        } else {
            pb.current_path
                .as_deref()
                .and_then(|p| std::path::Path::new(p).file_stem())
                .map(|s| s.to_string_lossy().to_string())
                .unwrap_or_default()
        };

        DevicePlaybackSnapshot {
            device_id: cfg.device_id,
            device_name: cfg.device_name,
            platform: crate::platform::current_os_id().to_string(),
            lan_urls: urls,
            playing: pb.playing && !pb.paused,
            paused: pb.paused,
            track_title,
            track_artist: meta.artist,
            track_album: meta.album,
            track_path: meta.path.or(pb.current_path),
            format: if !meta.format.is_empty() {
                meta.format
            } else {
                pb.signal_path.source_format.unwrap_or_default()
            },
            sample_rate: meta.sample_rate.or(pb.signal_path.source_sample_rate),
            bit_depth: meta.bit_depth.or(pb.signal_path.source_bit_depth),
            position_ms: pb.position_ms,
            duration_ms: pb.duration_ms,
            volume: pb.volume,
            muted: pb.muted,
            shuffle: meta.shuffle,
            repeat_mode: if meta.repeat_mode.is_empty() {
                "off".to_string()
            } else {
                meta.repeat_mode
            },
            updated_at_ms: now_ms(),
        }
    }

    pub fn get_state_payload(&self, audio: &AudioEngine) -> ConnectStatePayload {
        let cfg = ensure_connect_identity();
        let local_device = self.build_local_snapshot(audio);
        let devices = self.remote_devices.lock().clone();
        let lan_urls = self.lan_urls.lock().clone();
        ConnectStatePayload {
            local_device,
            devices,
            lan_urls,
            token: cfg.token,
            enabled: cfg.enabled,
        }
    }

    pub fn upsert_remote_device(&self, dev: DevicePlaybackSnapshot) {
        let local_id = ensure_connect_identity().device_id;
        if dev.device_id.trim().is_empty() || dev.device_id == local_id {
            return;
        }
        let mut list = self.remote_devices.lock();
        if let Some(existing) = list.iter_mut().find(|d| d.device_id == dev.device_id) {
            *existing = dev;
        } else {
            list.push(dev);
        }
        list.sort_by(|a, b| b.updated_at_ms.cmp(&a.updated_at_ms));
    }

    pub fn execute_local_command(
        &self,
        audio: &AudioEngine,
        app: &AppHandle,
        action: &str,
        value: Option<f64>,
    ) {
        match action {
            "toggle_pause" => {
                if audio.has_loaded_track() {
                    audio.toggle_pause();
                } else {
                    let _ = app.emit("mpris-play", ());
                }
            }
            "play" => {
                if audio.has_loaded_track() {
                    audio.play();
                } else {
                    let _ = app.emit("mpris-play", ());
                }
            }
            "pause" => {
                if audio.has_loaded_track() {
                    audio.pause();
                }
            }
            "next" => {
                let _ = app.emit("mpris-next", ());
            }
            "prev" => {
                let _ = app.emit("mpris-prev", ());
            }
            "seek" => {
                if let Some(v) = value {
                    audio.seek_to(v.max(0.0) as u64);
                }
            }
            "volume" => {
                if let Some(v) = value {
                    let clamped = v.clamp(0.0, 100.0);
                    audio.set_volume(clamped);
                    let mut s = library::load_app_settings();
                    s.volume = clamped;
                    let _ = library::save_app_settings(&s);
                }
            }
            "toggle_mute" => {
                audio.toggle_mute();
            }
            "toggle_shuffle" => {
                let _ = app.emit("connect-toggle-shuffle", ());
            }
            "cycle_repeat" => {
                let _ = app.emit("connect-cycle-repeat", ());
            }
            _ => {}
        }
    }

    pub fn start(self: &Arc<Self>, audio: Arc<AudioEngine>, app: AppHandle) {
        let cfg = ensure_connect_identity();
        if let Some(fid) = cfg.connect_file_id.clone() {
            *self.cloud_file_id.lock() = Some(fid);
        }

        // 1. Spawn LAN Direct HTTP/1.1 Server
        let lan_self = Arc::clone(self);
        let lan_audio = Arc::clone(&audio);
        let lan_app = app.clone();
        tauri::async_runtime::spawn(async move {
            let bind_port = ensure_connect_identity().lan_port;
            let listener = match TcpListener::bind(SocketAddr::from(([0, 0, 0, 0], bind_port))).await
            {
                Ok(l) => l,
                Err(_) => match TcpListener::bind(SocketAddr::from(([0, 0, 0, 0], 0))).await {
                    Ok(l) => l,
                    Err(_) => return,
                },
            };
            let actual_port = listener.local_addr().map(|a| a.port()).unwrap_or(bind_port);
            let refresh_urls = |handle: &ConnectHandle| {
                let urls: Vec<String> = discover_lan_ipv4s()
                    .into_iter()
                    .map(|ip| format!("http://{}:{}", ip, actual_port))
                    .collect();
                *handle.lan_urls.lock() = urls;
            };
            refresh_urls(&lan_self);

            loop {
                match listener.accept().await {
                    Ok((stream, _)) => {
                        refresh_urls(&lan_self);
                        let h = Arc::clone(&lan_self);
                        let a = Arc::clone(&lan_audio);
                        let ap = lan_app.clone();
                        tauri::async_runtime::spawn(async move {
                            let _ = handle_lan_http_conn(stream, h, a, ap).await;
                        });
                    }
                    Err(_) => {
                        tokio::time::sleep(Duration::from_millis(250)).await;
                    }
                }
            }
        });

        // 2. Spawn Cloud Relay Sync Loop (Google Drive)
        let cloud_self = Arc::clone(self);
        let cloud_audio = Arc::clone(&audio);
        let cloud_app = app;
        tauri::async_runtime::spawn(async move {
            let mut last_sig = String::new();
            let mut last_push = std::time::Instant::now() - Duration::from_secs(30);
            loop {
                tokio::time::sleep(Duration::from_secs(4)).await;
                let settings = library::load_app_settings();
                if !settings.connect.enabled {
                    continue;
                }
                let st = gdrive::get_status();
                if !st.connected {
                    continue;
                }
                let snap = cloud_self.build_local_snapshot(&cloud_audio);
                let sig = format!(
                    "{}|{}|{}|{}|{}|{}|{}|{}",
                    snap.playing,
                    snap.paused,
                    snap.track_title,
                    snap.track_artist,
                    snap.position_ms / 2000,
                    snap.volume.round() as i64,
                    snap.shuffle,
                    snap.repeat_mode
                );
                let force_write = sig != last_sig || last_push.elapsed() >= Duration::from_secs(10);
                if let Ok(payload) = cloud_self
                    .sync_cloud_internal(&cloud_audio, &cloud_app, force_write, Vec::new())
                    .await
                {
                    if force_write {
                        last_sig = sig;
                        last_push = std::time::Instant::now();
                    }
                    let _ = cloud_app.emit("connect-devices-updated", payload);
                }
            }
        });
    }

    pub async fn sync_cloud_now(
        &self,
        audio: &AudioEngine,
        app: &AppHandle,
    ) -> Result<ConnectStatePayload, String> {
        let payload = self.sync_cloud_internal(audio, app, true, Vec::new()).await?;
        let _ = app.emit("connect-devices-updated", payload.clone());
        Ok(payload)
    }

    async fn sync_cloud_internal(
        &self,
        audio: &AudioEngine,
        app: &AppHandle,
        force_write: bool,
        new_outgoing_commands: Vec<ConnectCommand>,
    ) -> Result<ConnectStatePayload, String> {
        let _guard = self.cloud_sync_lock.lock().await;
        let token = gdrive::ensure_access_token().await?;
        let client = gdrive::drive_http_client(20)?;
        let folder_id = gdrive::find_or_create_backup_folder(&client, &token).await?;

        let cached_fid = self.cloud_file_id.lock().clone();
        let file_id = if let Some(fid) = cached_fid {
            gdrive::ensure_file_in_folder(&client, &token, &fid, &folder_id).await;
            Some(fid)
        } else {
            let found = gdrive::search_file_by_name(
                &client,
                &token,
                CONNECT_STATE_FILE_NAME,
                Some(&folder_id),
            )
            .await
            .or(
                gdrive::search_file_by_name(&client, &token, CONNECT_STATE_FILE_NAME, None).await,
            );
            if let Some(ref f) = found {
                gdrive::ensure_file_in_folder(&client, &token, f, &folder_id).await;
                *self.cloud_file_id.lock() = Some(f.clone());
                let mut s = library::load_app_settings();
                if s.connect.connect_file_id.as_deref() != Some(f.as_str()) {
                    s.connect.connect_file_id = Some(f.clone());
                    let _ = library::save_app_settings(&s);
                }
            }
            found
        };

        let mut existing_doc: Option<ConnectCloudDoc> = None;
        if let Some(ref fid) = file_id {
            if let Ok(resp) = client
                .get(format!("{}/files/{}", gdrive::DRIVE_API_BASE, fid))
                .bearer_auth(&token)
                .query(&[("alt", "media")])
                .send()
                .await
            {
                if resp.status().is_success() {
                    if let Ok(text) = resp.text().await {
                        if let Ok(parsed) = serde_json::from_str::<ConnectCloudDoc>(&text) {
                            existing_doc = Some(parsed);
                        }
                    }
                } else if resp.status().as_u16() == 404 {
                    *self.cloud_file_id.lock() = None;
                }
            }
        }

        let now = now_ms();
        let local_snap = self.build_local_snapshot(audio);
        let executed_snapshot = self.executed_cmd_ids.lock().clone();
        let (doc_first, incoming_cmds, remote_devs) = merge_connect_doc(
            existing_doc,
            &local_snap,
            &executed_snapshot,
            &new_outgoing_commands,
            now,
        );

        let mut newly_executed = Vec::new();
        for cmd in &incoming_cmds {
            let is_new = self.executed_cmd_ids.lock().insert(cmd.id.clone());
            if is_new {
                self.execute_local_command(audio, app, &cmd.action, cmd.value);
                newly_executed.push(cmd.id.clone());
            }
        }

        let doc_to_write = if !newly_executed.is_empty() {
            let updated_local = self.build_local_snapshot(audio);
            let executed_all = self.executed_cmd_ids.lock().clone();
            let (remerged, _, _) =
                merge_connect_doc(Some(doc_first), &updated_local, &executed_all, &[], now_ms());
            remerged
        } else {
            doc_first
        };

        *self.remote_devices.lock() = remote_devs.clone();

        if force_write
            || file_id.is_none()
            || !newly_executed.is_empty()
            || !new_outgoing_commands.is_empty()
        {
            let json_str = serde_json::to_string(&doc_to_write).map_err(|e| e.to_string())?;
            let existing_fid = self.cloud_file_id.lock().clone();
            let uploaded_id = gdrive::upload_drive_json_file(
                &client,
                &token,
                &folder_id,
                existing_fid.as_deref(),
                CONNECT_STATE_FILE_NAME,
                &json_str,
            )
            .await?;
            *self.cloud_file_id.lock() = Some(uploaded_id.clone());
            let mut s = library::load_app_settings();
            if s.connect.connect_file_id.as_deref() != Some(uploaded_id.as_str()) {
                s.connect.connect_file_id = Some(uploaded_id);
                let _ = library::save_app_settings(&s);
            }
        }

        Ok(self.get_state_payload(audio))
    }

    pub async fn send_remote_command(
        &self,
        audio: &AudioEngine,
        app: &AppHandle,
        target_device_id: &str,
        action: &str,
        value: Option<f64>,
    ) -> Result<(Option<DevicePlaybackSnapshot>, String), String> {
        let cfg = ensure_connect_identity();
        let target_opt = self
            .remote_devices
            .lock()
            .iter()
            .find(|d| d.device_id == target_device_id)
            .cloned();

        // 1. Try LAN Direct HTTP if the target advertises reachable LAN URLs
        if let Some(ref target) = target_opt {
            if !target.lan_urls.is_empty() && !cfg.token.trim().is_empty() {
                if let Ok(client) = reqwest::Client::builder()
                    .timeout(Duration::from_millis(1500))
                    .build()
                {
                    let body = serde_json::json!({
                        "action": action,
                        "value": value,
                    });
                    for base in &target.lan_urls {
                        let url = format!("{}/api/command", base.trim_end_matches('/'));
                        if let Ok(resp) = client
                            .post(&url)
                            .header("X-Symphotific-Token", cfg.token.trim())
                            .json(&body)
                            .send()
                            .await
                        {
                            if resp.status().is_success() {
                                if let Ok(updated) = resp.json::<DevicePlaybackSnapshot>().await {
                                    self.upsert_remote_device(updated.clone());
                                    return Ok((Some(updated), "lan".to_string()));
                                }
                                return Ok((None, "lan".to_string()));
                            }
                        }
                    }
                }
            }
        }

        // 2. Fall back to Google Drive Cloud Relay
        let cmd = ConnectCommand {
            id: format!("cmd-{}-{}", now_ms(), hex_random(4)),
            from_device_id: cfg.device_id,
            target_device_id: target_device_id.to_string(),
            action: action.to_string(),
            value,
            created_at_ms: now_ms(),
        };
        let payload = self
            .sync_cloud_internal(audio, app, true, vec![cmd])
            .await?;
        let _ = app.emit("connect-devices-updated", payload.clone());
        let updated = payload
            .devices
            .into_iter()
            .find(|d| d.device_id == target_device_id);
        Ok((updated, "cloud".to_string()))
    }

    pub async fn probe_manual_lan_device(
        &self,
        host_port: &str,
        token: &str,
    ) -> Result<DevicePlaybackSnapshot, String> {
        let trimmed = host_port.trim().trim_end_matches('/');
        if trimmed.is_empty() {
            return Err("Enter host:port (e.g. 192.168.1.50:17892)".to_string());
        }
        let base = if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
            trimmed.to_string()
        } else {
            format!("http://{}", trimmed)
        };
        let eff_token = if token.trim().is_empty() {
            ensure_connect_identity().token
        } else {
            token.trim().to_string()
        };
        let client = reqwest::Client::builder()
            .timeout(Duration::from_millis(2500))
            .build()
            .map_err(|e| e.to_string())?;
        let resp = client
            .get(format!("{}/api/status", base))
            .header("X-Symphotific-Token", eff_token)
            .send()
            .await
            .map_err(|e| format!("Could not reach {}: {}", base, e))?;
        if !resp.status().is_success() {
            return Err(format!("Device rejected request (HTTP {})", resp.status()));
        }
        let mut dev = resp
            .json::<DevicePlaybackSnapshot>()
            .await
            .map_err(|e| format!("Invalid device status JSON: {}", e))?;
        if !dev.lan_urls.contains(&base) {
            dev.lan_urls.insert(0, base);
        }
        self.upsert_remote_device(dev.clone());
        Ok(dev)
    }
}

async fn handle_lan_http_conn(
    mut stream: TcpStream,
    connect: Arc<ConnectHandle>,
    audio: Arc<AudioEngine>,
    app: AppHandle,
) -> Result<(), String> {
    let mut buf = Vec::with_capacity(2048);
    let mut tmp = [0u8; 2048];
    let mut header_end: Option<usize> = None;

    loop {
        if buf.len() >= 16_384 {
            break;
        }
        let n = tokio::time::timeout(Duration::from_secs(3), stream.read(&mut tmp))
            .await
            .map_err(|_| "Timeout reading LAN request".to_string())?
            .map_err(|e| e.to_string())?;
        if n == 0 {
            break;
        }
        buf.extend_from_slice(&tmp[..n]);
        if let Some(pos) = buf.windows(4).position(|w| w == b"\r\n\r\n") {
            header_end = Some(pos + 4);
            break;
        }
    }

    let Some(hend) = header_end else {
        let _ = write_http_json(&mut stream, "400 Bad Request", r#"{"error":"Malformed HTTP"}"#).await;
        return Ok(());
    };

    let (method, path, headers, content_len) = {
        let header_str = String::from_utf8_lossy(&buf[..hend]);
        let mut lines = header_str.lines();
        let request_line = lines.next().unwrap_or("");
        let mut parts = request_line.split_whitespace();
        let method = parts.next().unwrap_or("").to_string();
        let path = parts
            .next()
            .unwrap_or("")
            .split('?')
            .next()
            .unwrap_or("")
            .to_string();

        let mut headers = HashMap::new();
        for line in lines {
            if let Some((k, v)) = line.split_once(':') {
                headers.insert(k.trim().to_ascii_lowercase(), v.trim().to_string());
            }
        }

        let content_len = headers
            .get("content-length")
            .and_then(|v| v.parse::<usize>().ok())
            .unwrap_or(0)
            .min(16_384);

        (method, path, headers, content_len)
    };

    while buf.len() < hend + content_len {
        let n = tokio::time::timeout(Duration::from_secs(3), stream.read(&mut tmp))
            .await
            .map_err(|_| "Timeout reading body".to_string())?
            .map_err(|e| e.to_string())?;
        if n == 0 {
            break;
        }
        buf.extend_from_slice(&tmp[..n]);
    }

    let cfg = ensure_connect_identity();
    if !cfg.enabled {
        let _ = write_http_json(&mut stream, "503 Service Unavailable", r#"{"error":"Connect disabled"}"#).await;
        return Ok(());
    }
    if !verify_connect_token(&cfg.token, &headers) {
        let _ = write_http_json(&mut stream, "401 Unauthorized", r#"{"error":"Invalid connect token"}"#).await;
        return Ok(());
    }

    match (method.as_str(), path.as_str()) {
        ("GET", "/api/status") => {
            let snap = connect.build_local_snapshot(&audio);
            let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
            let _ = write_http_json(&mut stream, "200 OK", &json).await;
        }
        ("POST", "/api/command") => {
            let body_slice = &buf[hend..buf.len().min(hend + content_len)];
            let parsed = serde_json::from_slice::<RemoteCommandBody>(body_slice);
            match parsed {
                Ok(cmd) => {
                    connect.execute_local_command(&audio, &app, &cmd.action, cmd.value);
                    tokio::time::sleep(Duration::from_millis(35)).await;
                    let snap = connect.build_local_snapshot(&audio);
                    let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
                    let _ = write_http_json(&mut stream, "200 OK", &json).await;
                }
                Err(e) => {
                    let _ = write_http_json(
                        &mut stream,
                        "400 Bad Request",
                        &format!(r#"{{"error":"Invalid JSON: {}"}}"#, e.to_string().replace('"', "'")),
                    )
                    .await;
                }
            }
        }
        _ => {
            let _ = write_http_json(&mut stream, "404 Not Found", r#"{"error":"Not found"}"#).await;
        }
    }
    Ok(())
}

async fn write_http_json(stream: &mut TcpStream, status: &str, json_body: &str) -> Result<(), String> {
    let resp = format!(
        "HTTP/1.1 {}\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
        status,
        json_body.len(),
        json_body
    );
    stream
        .write_all(resp.as_bytes())
        .await
        .map_err(|e| e.to_string())?;
    let _ = stream.flush().await;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn merges_connect_devices_deduplicates_and_prunes_stale_entries() {
        let now = 2_000_000_000i64;
        let local = DevicePlaybackSnapshot {
            device_id: "lin-1".to_string(),
            device_name: "Arch Box".to_string(),
            platform: "linux".to_string(),
            playing: true,
            track_title: "Song A".to_string(),
            updated_at_ms: now,
            ..Default::default()
        };
        let phone = DevicePlaybackSnapshot {
            device_id: "and-1".to_string(),
            device_name: "Pixel Phone".to_string(),
            platform: "android".to_string(),
            updated_at_ms: now - 5_000,
            ..Default::default()
        };
        let stale_dev = DevicePlaybackSnapshot {
            device_id: "old-9".to_string(),
            device_name: "Old".to_string(),
            updated_at_ms: now - DEVICE_TTL_MS - 1_000,
            ..Default::default()
        };

        let existing = ConnectCloudDoc {
            version: 1,
            updated_at_ms: now - 2_000,
            devices: vec![phone, stale_dev],
            commands: vec![
                ConnectCommand {
                    id: "c1".to_string(),
                    from_device_id: "and-1".to_string(),
                    target_device_id: "lin-1".to_string(),
                    action: "next".to_string(),
                    value: None,
                    created_at_ms: now - 1_000,
                },
                ConnectCommand {
                    id: "c_done".to_string(),
                    from_device_id: "and-1".to_string(),
                    target_device_id: "lin-1".to_string(),
                    action: "pause".to_string(),
                    value: None,
                    created_at_ms: now - 1_000,
                },
                ConnectCommand {
                    id: "c_expired".to_string(),
                    from_device_id: "and-1".to_string(),
                    target_device_id: "lin-1".to_string(),
                    action: "prev".to_string(),
                    value: None,
                    created_at_ms: now - COMMAND_TTL_MS - 500,
                },
                ConnectCommand {
                    id: "c_for_phone".to_string(),
                    from_device_id: "lin-1".to_string(),
                    target_device_id: "and-1".to_string(),
                    action: "volume".to_string(),
                    value: Some(60.0),
                    created_at_ms: now - 500,
                },
            ],
        };

        let mut executed = HashSet::new();
        executed.insert("c_done".to_string());

        let (doc, pending_local, remotes) =
            merge_connect_doc(Some(existing), &local, &executed, &[], now);

        assert_eq!(pending_local.len(), 1);
        assert_eq!(pending_local[0].id, "c1");
        assert_eq!(remotes.len(), 1);
        assert_eq!(remotes[0].device_id, "and-1");
        assert_eq!(doc.devices.len(), 2);
        assert_eq!(doc.commands.len(), 1);
        assert_eq!(doc.commands[0].id, "c_for_phone");
    }

    #[test]
    fn validates_connect_header_token() {
        let mut h = HashMap::new();
        h.insert("x-symphotific-token".to_string(), "secret-abc".to_string());
        assert!(verify_connect_token("secret-abc", &h));
        assert!(!verify_connect_token("wrong", &h));
        assert!(!verify_connect_token("", &h));
    }
}
