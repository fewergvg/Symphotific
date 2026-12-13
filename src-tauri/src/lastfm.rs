use crate::library;
use crate::models::{LastFmAuthToken, LastFmStatus};
use serde_json::Value;
use std::collections::BTreeMap;
use std::time::{Duration, Instant};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;

const LASTFM_ENDPOINT: &str = "https://ws.audioscrobbler.com/2.0/";

fn builtin_app_credentials() -> Option<(String, String)> {
    let env_key = std::env::var("SYMPHOTIFIC_LASTFM_API_KEY")
        .ok()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty());
    let env_sec = std::env::var("SYMPHOTIFIC_LASTFM_API_SECRET")
        .ok()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty());
    if let (Some(k), Some(s)) = (env_key, env_sec) {
        return Some((k, s));
    }

    let baked_key = option_env!("SYMPHOTIFIC_LASTFM_API_KEY")
        .map(str::trim)
        .filter(|s| !s.is_empty());
    let baked_sec = option_env!("SYMPHOTIFIC_LASTFM_API_SECRET")
        .map(str::trim)
        .filter(|s| !s.is_empty());
    if let (Some(k), Some(s)) = (baked_key, baked_sec) {
        return Some((k.to_string(), s.to_string()));
    }

    None
}

pub fn has_builtin_app_key() -> bool {
    builtin_app_credentials().is_some()
}

pub fn resolve_api_credentials(
    override_key: &str,
    override_secret: &str,
    settings: &crate::models::AppSettings,
) -> Option<(String, String, bool)> {
    let ok = override_key.trim();
    let os = override_secret.trim();
    if !ok.is_empty() && !os.is_empty() {
        return Some((ok.to_string(), os.to_string(), true));
    }
    let sk = settings.lastfm.api_key.trim();
    let ss = settings.lastfm.api_secret.trim();
    if !sk.is_empty() && !ss.is_empty() {
        return Some((sk.to_string(), ss.to_string(), true));
    }
    builtin_app_credentials().map(|(k, s)| (k, s, false))
}

fn pct_decode(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        match bytes[i] {
            b'+' => {
                out.push(b' ');
                i += 1;
            }
            b'%' if i + 2 < bytes.len() => {
                if let Ok(hex) = std::str::from_utf8(&bytes[i + 1..i + 3]) {
                    if let Ok(val) = u8::from_str_radix(hex, 16) {
                        out.push(val);
                        i += 3;
                        continue;
                    }
                }
                out.push(bytes[i]);
                i += 1;
            }
            other => {
                out.push(other);
                i += 1;
            }
        }
    }
    String::from_utf8_lossy(&out).to_string()
}

pub fn parse_lastfm_callback_token(http_request: &str) -> Option<String> {
    let first_line = http_request.lines().next()?;
    let target = first_line.split_whitespace().nth(1)?;
    let (path, query) = target.split_once('?')?;
    if !path.starts_with("/lastfm-callback") {
        return None;
    }
    for pair in query.split('&') {
        if let Some((k, v)) = pair.split_once('=') {
            if k == "token" {
                let decoded = pct_decode(v).trim().to_string();
                if !decoded.is_empty() {
                    return Some(decoded);
                }
            }
        }
    }
    None
}

// ---------- RFC 1321 MD5 (Pure Rust) ----------

pub fn md5_hex(data: &[u8]) -> String {
    const S: [u32; 64] = [
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
    ];
    const K: [u32; 64] = [
        0xd76aa478, 0xe8c7b756, 0x242070db, 0xc1bdceee,
        0xf57c0faf, 0x4787c62a, 0xa8304613, 0xfd469501,
        0x698098d8, 0x8b44f7af, 0xffff5bb1, 0x895cd7be,
        0x6b901122, 0xfd987193, 0xa679438e, 0x49b40821,
        0xf61e2562, 0xc040b340, 0x265e5a51, 0xe9b6c7aa,
        0xd62f105d, 0x02441453, 0xd8a1e681, 0xe7d3fbc8,
        0x21e1cde6, 0xc33707d6, 0xf4d50d87, 0x455a14ed,
        0xa9e3e905, 0xfcefa3f8, 0x676f02d9, 0x8d2a4c8a,
        0xfffa3942, 0x8771f681, 0x6d9d6122, 0xfde5380c,
        0xa4beea44, 0x4bdecfa9, 0xf6bb4b60, 0xbebfbc70,
        0x289b7ec6, 0xeaa127fa, 0xd4ef3085, 0x04881d05,
        0xd9d4d039, 0xe6db99e5, 0x1fa27cf8, 0xc4ac5665,
        0xf4292244, 0x432aff97, 0xab9423a7, 0xfc93a039,
        0x655b59c3, 0x8f0ccc92, 0xffeff47d, 0x85845dd1,
        0x6fa87e4f, 0xfe2ce6e0, 0xa3014314, 0x4e0811a1,
        0xf7537e82, 0xbd3af235, 0x2ad7d2bb, 0xeb86d391,
    ];

    let mut msg = data.to_vec();
    let orig_bit_len = (data.len() as u64).wrapping_mul(8);
    msg.push(0x80);
    while (msg.len() % 64) != 56 {
        msg.push(0);
    }
    msg.extend_from_slice(&orig_bit_len.to_le_bytes());

    let mut a0: u32 = 0x67452301;
    let mut b0: u32 = 0xefcdab89;
    let mut c0: u32 = 0x98badcfe;
    let mut d0: u32 = 0x10325476;

    for chunk in msg.chunks_exact(64) {
        let mut m = [0u32; 16];
        for (i, word) in m.iter_mut().enumerate() {
            *word = u32::from_le_bytes([
                chunk[i * 4],
                chunk[i * 4 + 1],
                chunk[i * 4 + 2],
                chunk[i * 4 + 3],
            ]);
        }

        let mut a = a0;
        let mut b = b0;
        let mut c = c0;
        let mut d = d0;

        for i in 0..64 {
            let (f, g) = match i {
                0..=15 => ((b & c) | ((!b) & d), i),
                16..=31 => ((d & b) | ((!d) & c), (5 * i + 1) % 16),
                32..=47 => (b ^ c ^ d, (3 * i + 5) % 16),
                _ => (c ^ (b | (!d)), (7 * i) % 16),
            };
            let temp = d;
            d = c;
            c = b;
            let sum = a.wrapping_add(f).wrapping_add(K[i]).wrapping_add(m[g]);
            b = b.wrapping_add(sum.rotate_left(S[i]));
            a = temp;
        }

        a0 = a0.wrapping_add(a);
        b0 = b0.wrapping_add(b);
        c0 = c0.wrapping_add(c);
        d0 = d0.wrapping_add(d);
    }

    let mut out = String::with_capacity(32);
    for val in [a0, b0, c0, d0] {
        for byte in val.to_le_bytes() {
            out.push_str(&format!("{:02x}", byte));
        }
    }
    out
}

pub fn sign_params(params: &BTreeMap<String, String>, api_secret: &str) -> String {
    let mut sig_input = String::new();
    for (k, v) in params {
        if k == "format" || k == "callback" {
            continue;
        }
        sig_input.push_str(k);
        sig_input.push_str(v);
    }
    sig_input.push_str(api_secret.trim());
    md5_hex(sig_input.as_bytes())
}

fn build_client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .user_agent("Symphotific/0.4.10 (https://github.com/fewergvg/Symphotific)")
        .timeout(Duration::from_secs(12))
        .build()
        .map_err(|e| e.to_string())
}

#[derive(Debug)]
struct LastFmApiError {
    code: Option<i64>,
    message: String,
}

impl LastFmApiError {
    fn is_invalid_session(&self) -> bool {
        self.code == Some(9) || self.code == Some(4)
    }
}

async fn call_get(
    params: BTreeMap<String, String>,
    api_secret: &str,
) -> Result<Value, LastFmApiError> {
    let mut signed = params;
    let sig = sign_params(&signed, api_secret);
    signed.insert("api_sig".to_string(), sig);
    signed.insert("format".to_string(), "json".to_string());

    let client = build_client().map_err(|m| LastFmApiError {
        code: None,
        message: m,
    })?;
    let resp = client
        .get(LASTFM_ENDPOINT)
        .query(&signed)
        .send()
        .await
        .map_err(|e| LastFmApiError {
            code: None,
            message: format!("Network error: {}", e),
        })?;

    parse_lastfm_response(resp).await
}

fn encode_form_urlencoded(params: &BTreeMap<String, String>) -> String {
    let mut out = String::new();
    for (idx, (k, v)) in params.iter().enumerate() {
        if idx > 0 {
            out.push('&');
        }
        push_pct_encoded(&mut out, k);
        out.push('=');
        push_pct_encoded(&mut out, v);
    }
    out
}

fn push_pct_encoded(out: &mut String, input: &str) {
    for &b in input.as_bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char);
            }
            b' ' => out.push('+'),
            _ => out.push_str(&format!("%{:02X}", b)),
        }
    }
}

async fn call_post(
    params: BTreeMap<String, String>,
    api_secret: &str,
) -> Result<Value, LastFmApiError> {
    let mut signed = params;
    let sig = sign_params(&signed, api_secret);
    signed.insert("api_sig".to_string(), sig);
    signed.insert("format".to_string(), "json".to_string());

    let client = build_client().map_err(|m| LastFmApiError {
        code: None,
        message: m,
    })?;
    let body = encode_form_urlencoded(&signed);
    let resp = client
        .post(LASTFM_ENDPOINT)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .body(body)
        .send()
        .await
        .map_err(|e| LastFmApiError {
            code: None,
            message: format!("Network error: {}", e),
        })?;

    parse_lastfm_response(resp).await
}

async fn parse_lastfm_response(resp: reqwest::Response) -> Result<Value, LastFmApiError> {
    let status = resp.status();
    let json: Value = resp.json().await.map_err(|e| LastFmApiError {
        code: None,
        message: format!("Invalid Last.fm response ({}): {}", status, e),
    })?;

    if let Some(code) = json.get("error").and_then(|c| c.as_i64()) {
        let msg = json
            .get("message")
            .and_then(|m| m.as_str())
            .unwrap_or("Unknown Last.fm error")
            .to_string();
        return Err(LastFmApiError {
            code: Some(code),
            message: format!("Last.fm error {}: {}", code, msg),
        });
    }

    if !status.is_success() {
        return Err(LastFmApiError {
            code: None,
            message: format!("Last.fm HTTP {}", status),
        });
    }

    Ok(json)
}

pub fn get_status() -> LastFmStatus {
    let settings = library::load_app_settings();
    let has_builtin = has_builtin_app_key();
    let has_keys = resolve_api_credentials("", "", &settings).is_some();
    let connected = settings
        .lastfm
        .session_key
        .as_deref()
        .is_some_and(|s| !s.trim().is_empty())
        && has_keys;

    LastFmStatus {
        connected,
        username: settings.lastfm.username,
        pending_scrobbles: library::count_pending_scrobbles(),
        has_builtin_key: has_builtin,
    }
}

pub async fn web_login(api_key: &str, api_secret: &str) -> Result<LastFmStatus, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, is_custom)) = resolve_api_credentials(api_key, api_secret, &settings)
    else {
        return Err(
            "No Last.fm API Key configured. Expand 'Advanced: Custom API Key' to paste a free key from last.fm/api/account/create (syncs across all devices via Google Drive), or set SYMPHOTIFIC_LASTFM_API_KEY / _SECRET when building."
                .to_string(),
        );
    };

    let listener = TcpListener::bind("127.0.0.1:0")
        .await
        .map_err(|e| format!("Failed starting local Last.fm callback server: {}", e))?;
    let port = listener
        .local_addr()
        .map_err(|e| e.to_string())?
        .port();
    let callback_url = format!("http://127.0.0.1:{}/lastfm-callback", port);
    let mut encoded_cb = String::new();
    push_pct_encoded(&mut encoded_cb, &callback_url);

    let auth_url = format!(
        "https://www.last.fm/api/auth/?api_key={}&cb={}",
        key, encoded_cb
    );
    let _ = crate::platform::open_in_browser_or_shell(&auth_url);

    let deadline = Instant::now() + Duration::from_secs(180);
    let token = loop {
        let remaining = deadline.saturating_duration_since(Instant::now());
        if remaining.is_zero() {
            return Err("Timed out waiting for Last.fm authorization in browser (180s).".to_string());
        }
        let (mut socket, _) = tokio::time::timeout(remaining, listener.accept())
            .await
            .map_err(|_| "Timed out waiting for Last.fm authorization in browser (180s).".to_string())?
            .map_err(|e| format!("Last.fm callback accept failed: {}", e))?;

        let mut buf = vec![0u8; 8192];
        let n = tokio::time::timeout(Duration::from_secs(10), socket.read(&mut buf))
            .await
            .map_err(|_| "Timed out reading Last.fm browser callback.".to_string())?
            .map_err(|e| e.to_string())?;
        let req_str = String::from_utf8_lossy(&buf[..n]).to_string();

        if let Some(tok) = parse_lastfm_callback_token(&req_str) {
            let html = r#"<!doctype html><html><body style="font-family:system-ui,sans-serif;background:#111;color:#f5f5f5;display:flex;align-items:center;justify-content:center;height:100vh;margin:0"><div style="text-align:center;max-width:420px;padding:28px;border-radius:16px;background:#1b1b22;border:1px solid #2e2e3a"><h2>Connected to Last.fm</h2><p style="color:#b8b8c6">Symphotific received your session token. You can close this tab and return to the app.</p></div></body></html>"#;
            let resp = format!(
                "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
                html.len(),
                html
            );
            let _ = socket.write_all(resp.as_bytes()).await;
            let _ = socket.shutdown().await;
            break tok;
        } else {
            let empty_resp =
                "HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            let _ = socket.write_all(empty_resp.as_bytes()).await;
            let _ = socket.shutdown().await;
        }
    };

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "auth.getSession".to_string());
    params.insert("api_key".to_string(), key.clone());
    params.insert("token".to_string(), token);

    let res = call_get(params, &secret).await.map_err(|e| e.message)?;
    persist_session_response(&key, &secret, is_custom, &res)
}

pub async fn start_browser_auth(
    api_key: &str,
    api_secret: &str,
) -> Result<LastFmAuthToken, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, is_custom)) = resolve_api_credentials(api_key, api_secret, &settings)
    else {
        return Err("Last.fm API Key and API Secret are required".to_string());
    };

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "auth.getToken".to_string());
    params.insert("api_key".to_string(), key.clone());

    let res = call_get(params, &secret).await.map_err(|e| e.message)?;
    let token = res
        .get("token")
        .and_then(|t| t.as_str())
        .filter(|s| !s.is_empty())
        .ok_or_else(|| "Last.fm did not return an auth token".to_string())?
        .to_string();

    if is_custom {
        let mut updated = library::load_app_settings();
        updated.lastfm.api_key = key.clone();
        updated.lastfm.api_secret = secret;
        let _ = library::save_app_settings(&updated);
    }

    let auth_url = format!(
        "https://www.last.fm/api/auth/?api_key={}&token={}",
        key, token
    );
    let _ = crate::platform::open_in_browser_or_shell(&auth_url);

    Ok(LastFmAuthToken { token, auth_url })
}

pub async fn complete_browser_auth(
    api_key: &str,
    api_secret: &str,
    token: &str,
) -> Result<LastFmStatus, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, is_custom)) = resolve_api_credentials(api_key, api_secret, &settings)
    else {
        return Err("API Key and API Secret are required".to_string());
    };
    let tok = token.trim().to_string();
    if tok.is_empty() {
        return Err("Last.fm auth token is required".to_string());
    }

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "auth.getSession".to_string());
    params.insert("api_key".to_string(), key.clone());
    params.insert("token".to_string(), tok);

    let res = call_get(params, &secret).await.map_err(|e| e.message)?;
    persist_session_response(&key, &secret, is_custom, &res)
}

pub async fn login_mobile_session(
    api_key: &str,
    api_secret: &str,
    username: &str,
    password: &str,
) -> Result<LastFmStatus, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, is_custom)) = resolve_api_credentials(api_key, api_secret, &settings)
    else {
        return Err("API Key and API Secret are required".to_string());
    };
    let user = username.trim().to_string();
    if user.is_empty() || password.is_empty() {
        return Err("Last.fm Username and Password are required".to_string());
    }

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "auth.getMobileSession".to_string());
    params.insert("api_key".to_string(), key.clone());
    params.insert("username".to_string(), user);
    params.insert("password".to_string(), password.to_string());

    let res = call_post(params, &secret).await.map_err(|e| e.message)?;
    persist_session_response(&key, &secret, is_custom, &res)
}

fn persist_session_response(
    api_key: &str,
    api_secret: &str,
    is_custom: bool,
    res: &Value,
) -> Result<LastFmStatus, String> {
    let session = res
        .get("session")
        .ok_or_else(|| "Last.fm response missing session object".to_string())?;
    let sk = session
        .get("key")
        .and_then(|k| k.as_str())
        .filter(|s| !s.is_empty())
        .ok_or_else(|| "Last.fm response missing session key".to_string())?
        .to_string();
    let name = session
        .get("name")
        .and_then(|n| n.as_str())
        .map(|s| s.to_string());

    let mut settings = library::load_app_settings();
    settings.lastfm.enabled = true;
    if is_custom {
        settings.lastfm.api_key = api_key.to_string();
        settings.lastfm.api_secret = api_secret.to_string();
    }
    settings.lastfm.session_key = Some(sk);
    settings.lastfm.username = name;
    library::save_app_settings(&settings)?;
    library::touch_profile_updated_at();

    Ok(get_status())
}

pub fn disconnect() -> Result<LastFmStatus, String> {
    let mut settings = library::load_app_settings();
    settings.lastfm.session_key = None;
    settings.lastfm.username = None;
    library::save_app_settings(&settings)?;
    library::touch_profile_updated_at();
    Ok(get_status())
}

fn active_credentials(settings: &crate::models::AppSettings) -> Option<(String, String, String)> {
    if !settings.lastfm.enabled {
        return None;
    }
    let (key, secret, _) = resolve_api_credentials("", "", settings)?;
    let sk = settings.lastfm.session_key.as_deref()?.trim();
    if sk.is_empty() {
        return None;
    }
    Some((key, secret, sk.to_string()))
}

pub async fn update_now_playing(
    artist: &str,
    track: &str,
    album: &str,
    album_artist: &str,
    duration_secs: u64,
) -> Result<(), String> {
    let settings = library::load_app_settings();
    if !settings.lastfm.send_now_playing {
        return Ok(());
    }
    let Some((key, secret, sk)) = active_credentials(&settings) else {
        return Ok(());
    };
    if artist.trim().is_empty() || track.trim().is_empty() {
        return Ok(());
    }

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "track.updateNowPlaying".to_string());
    params.insert("api_key".to_string(), key);
    params.insert("sk".to_string(), sk);
    params.insert("artist".to_string(), artist.trim().to_string());
    params.insert("track".to_string(), track.trim().to_string());
    if !album.trim().is_empty() && album.trim() != "Unknown Album" {
        params.insert("album".to_string(), album.trim().to_string());
    }
    if !album_artist.trim().is_empty() && album_artist.trim() != "Unknown Artist" {
        params.insert("albumArtist".to_string(), album_artist.trim().to_string());
    }
    if duration_secs > 0 {
        params.insert("duration".to_string(), duration_secs.to_string());
    }

    call_post(params, &secret).await.map_err(|e| e.message)?;
    Ok(())
}

pub async fn scrobble_track(
    artist: &str,
    track: &str,
    album: &str,
    album_artist: &str,
    duration_secs: u64,
    timestamp: i64,
) -> Result<bool, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, sk)) = active_credentials(&settings) else {
        return Ok(false);
    };
    if artist.trim().is_empty() || track.trim().is_empty() {
        return Ok(false);
    }

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "track.scrobble".to_string());
    params.insert("api_key".to_string(), key);
    params.insert("sk".to_string(), sk);
    params.insert("artist[0]".to_string(), artist.trim().to_string());
    params.insert("track[0]".to_string(), track.trim().to_string());
    params.insert("timestamp[0]".to_string(), timestamp.to_string());
    if !album.trim().is_empty() && album.trim() != "Unknown Album" {
        params.insert("album[0]".to_string(), album.trim().to_string());
    }
    if !album_artist.trim().is_empty() && album_artist.trim() != "Unknown Artist" {
        params.insert(
            "albumArtist[0]".to_string(),
            album_artist.trim().to_string(),
        );
    }
    if duration_secs > 0 {
        params.insert("duration[0]".to_string(), duration_secs.to_string());
    }

    match call_post(params, &secret).await {
        Ok(_) => {
            let _ = flush_pending_scrobbles().await;
            Ok(true)
        }
        Err(e) => {
            if !e.is_invalid_session() {
                let _ = library::enqueue_pending_scrobble(
                    artist.trim(),
                    track.trim(),
                    album.trim(),
                    album_artist.trim(),
                    duration_secs,
                    timestamp,
                );
            }
            Err(e.message)
        }
    }
}

pub async fn flush_pending_scrobbles() -> Result<u32, String> {
    let settings = library::load_app_settings();
    let Some((key, secret, sk)) = active_credentials(&settings) else {
        return Ok(0);
    };

    let batch = library::get_pending_scrobbles(50)?;
    if batch.is_empty() {
        return Ok(0);
    }

    let mut params = BTreeMap::new();
    params.insert("method".to_string(), "track.scrobble".to_string());
    params.insert("api_key".to_string(), key);
    params.insert("sk".to_string(), sk);

    let mut ids = Vec::with_capacity(batch.len());
    for (i, item) in batch.iter().enumerate() {
        ids.push(item.id);
        params.insert(format!("artist[{}]", i), item.artist.clone());
        params.insert(format!("track[{}]", i), item.track.clone());
        params.insert(format!("timestamp[{}]", i), item.timestamp.to_string());
        if !item.album.is_empty() && item.album != "Unknown Album" {
            params.insert(format!("album[{}]", i), item.album.clone());
        }
        if !item.album_artist.is_empty() && item.album_artist != "Unknown Artist" {
            params.insert(format!("albumArtist[{}]", i), item.album_artist.clone());
        }
        if item.duration_secs > 0 {
            params.insert(format!("duration[{}]", i), item.duration_secs.to_string());
        }
    }

    call_post(params, &secret).await.map_err(|e| e.message)?;
    library::delete_pending_scrobbles(&ids)?;
    Ok(ids.len() as u32)
}

pub async fn set_track_love(artist: &str, track: &str, loved: bool) -> Result<(), String> {
    let settings = library::load_app_settings();
    if !settings.lastfm.sync_love {
        return Ok(());
    }
    let Some((key, secret, sk)) = active_credentials(&settings) else {
        return Ok(());
    };
    if artist.trim().is_empty() || track.trim().is_empty() {
        return Ok(());
    }

    let mut params = BTreeMap::new();
    params.insert(
        "method".to_string(),
        if loved {
            "track.love".to_string()
        } else {
            "track.unlove".to_string()
        },
    );
    params.insert("api_key".to_string(), key);
    params.insert("sk".to_string(), sk);
    params.insert("artist".to_string(), artist.trim().to_string());
    params.insert("track".to_string(), track.trim().to_string());

    call_post(params, &secret).await.map_err(|e| e.message)?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn matches_rfc1321_md5_vectors() {
        assert_eq!(md5_hex(b""), "d41d8cd98f00b204e9800998ecf8427e");
        assert_eq!(md5_hex(b"abc"), "900150983cd24fb0d6963f7d28e17f72");
        assert_eq!(
            md5_hex(b"message digest"),
            "f96b697d7cb7938d525a2f31aaf161d0"
        );
    }

    #[test]
    fn signs_lastfm_params_sorted_excluding_format() {
        let mut params = BTreeMap::new();
        params.insert("track".to_string(), "怪獣の花唄".to_string());
        params.insert("artist".to_string(), "Vaundy".to_string());
        params.insert("method".to_string(), "track.updateNowPlaying".to_string());
        params.insert("api_key".to_string(), "mykey123".to_string());
        params.insert("format".to_string(), "json".to_string());

        let sig = sign_params(&params, "secret456");
        let expected_raw = "api_keymykey123artistVaundymethodtrack.updateNowPlayingtrack怪獣の花唄secret456";
        assert_eq!(sig, md5_hex(expected_raw.as_bytes()));
        assert_eq!(sig.len(), 32);
    }

    #[test]
    fn parses_lastfm_web_callback_token_from_http_request() {
        let req = "GET /lastfm-callback?token=abc%5F123+xyz HTTP/1.1\r\nHost: 127.0.0.1:41234\r\n\r\n";
        assert_eq!(
            parse_lastfm_callback_token(req).as_deref(),
            Some("abc_123 xyz")
        );
        let favicon = "GET /favicon.ico HTTP/1.1\r\nHost: 127.0.0.1:41234\r\n\r\n";
        assert_eq!(parse_lastfm_callback_token(favicon), None);
    }

    #[test]
    fn resolves_lastfm_credentials_with_override_and_settings_fallback() {
        let mut settings = crate::models::AppSettings::default();
        settings.lastfm.api_key = "saved-key".to_string();
        settings.lastfm.api_secret = "saved-sec".to_string();

        let (k1, s1, c1) = resolve_api_credentials("over-k", "over-s", &settings).unwrap();
        assert_eq!((k1.as_str(), s1.as_str(), c1), ("over-k", "over-s", true));

        let (k2, s2, c2) = resolve_api_credentials("", "", &settings).unwrap();
        assert_eq!((k2.as_str(), s2.as_str(), c2), ("saved-key", "saved-sec", true));
    }
}
