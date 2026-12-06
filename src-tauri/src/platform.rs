use std::path::PathBuf;
use std::process::Command;

#[cfg(target_os = "windows")]
const CREATE_NO_WINDOW_FLAG: u32 = 0x08000000;

/// Suppress extra console windows when spawning helper processes on Windows.
#[allow(unused_variables)]
pub fn hide_console_window(cmd: &mut Command) {
    #[cfg(target_os = "windows")]
    {
        use std::os::windows::process::CommandExt;
        cmd.creation_flags(CREATE_NO_WINDOW_FLAG);
    }
}

/// Open an external URL or local installer/file in the OS default handler.
pub fn open_in_browser_or_shell(target: &str) -> Result<(), String> {
    let trimmed = target.trim();
    if trimmed.is_empty() {
        return Err("Empty target path or URL".to_string());
    }

    #[cfg(target_os = "linux")]
    {
        Command::new("xdg-open")
            .arg(trimmed)
            .spawn()
            .map_err(|e| format!("Failed opening via xdg-open: {}", e))?;
        return Ok(());
    }

    #[cfg(target_os = "macos")]
    {
        Command::new("open")
            .arg(trimmed)
            .spawn()
            .map_err(|e| format!("Failed opening via open: {}", e))?;
        return Ok(());
    }

    #[cfg(target_os = "windows")]
    {
        let mut cmd = Command::new("cmd");
        cmd.args(["/C", "start", "", trimmed]);
        hide_console_window(&mut cmd);
        cmd.spawn()
            .map_err(|e| format!("Failed opening via Windows shell: {}", e))?;
        return Ok(());
    }

    #[allow(unreachable_code)]
    Err("Unsupported operating system".to_string())
}

pub fn current_os_id() -> &'static str {
    std::env::consts::OS
}

pub fn current_os_display_name() -> &'static str {
    match std::env::consts::OS {
        "linux" => "Linux",
        "macos" => "macOS",
        "windows" => "Windows",
        other => other,
    }
}

pub fn detect_hostname() -> Option<String> {
    #[cfg(unix)]
    {
        if let Ok(host) = std::fs::read_to_string("/etc/hostname") {
            let trimmed = host.trim();
            if !trimmed.is_empty() {
                return Some(trimmed.to_string());
            }
        }
        if let Ok(host) = std::env::var("HOSTNAME") {
            let trimmed = host.trim();
            if !trimmed.is_empty() {
                return Some(trimmed.to_string());
            }
        }
        if let Ok(out) = Command::new("hostname").output() {
            if out.status.success() {
                let s = String::from_utf8_lossy(&out.stdout).trim().to_string();
                if !s.is_empty() {
                    return Some(s);
                }
            }
        }
        None
    }

    #[cfg(target_os = "windows")]
    {
        std::env::var("COMPUTERNAME")
            .ok()
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty())
    }
}

pub fn find_mpv_binary() -> PathBuf {
    let mut candidates: Vec<PathBuf> = Vec::new();

    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            #[cfg(target_os = "windows")]
            {
                candidates.push(dir.join("mpv.exe"));
                candidates.push(dir.join("resources").join("mpv.exe"));
                candidates.push(dir.join("bin").join("mpv.exe"));
            }
            #[cfg(target_os = "macos")]
            {
                candidates.push(dir.join("mpv"));
                candidates.push(dir.join("../Resources/mpv"));
                candidates.push(dir.join("../Resources/bin/mpv"));
            }
            #[cfg(target_os = "linux")]
            {
                candidates.push(dir.join("mpv"));
                candidates.push(dir.join("bin/mpv"));
            }
        }
    }

    #[cfg(target_os = "macos")]
    {
        // Finder-launched macOS apps do not inherit Homebrew's PATH.
        candidates.push(PathBuf::from("/opt/homebrew/bin/mpv"));
        candidates.push(PathBuf::from("/usr/local/bin/mpv"));
        candidates.push(PathBuf::from("/Applications/mpv.app/Contents/MacOS/mpv"));
    }

    #[cfg(target_os = "windows")]
    {
        if let Ok(local_app) = std::env::var("LOCALAPPDATA") {
            candidates.push(PathBuf::from(&local_app).join("Programs").join("mpv").join("mpv.exe"));
            candidates.push(
                PathBuf::from(&local_app)
                    .join("Microsoft")
                    .join("WinGet")
                    .join("Links")
                    .join("mpv.exe"),
            );
        }
        candidates.push(PathBuf::from(r"C:\Program Files\mpv\mpv.exe"));
        candidates.push(PathBuf::from(r"C:\ProgramData\chocolatey\bin\mpv.exe"));
        if let Ok(profile) = std::env::var("USERPROFILE") {
            candidates.push(
                PathBuf::from(profile)
                    .join("scoop")
                    .join("shims")
                    .join("mpv.exe"),
            );
        }
    }

    for candidate in candidates {
        if candidate.is_file() {
            return candidate;
        }
    }

    PathBuf::from("mpv")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolves_os_identity_and_mpv_fallback() {
        let os_id = current_os_id();
        assert!(!os_id.is_empty());

        let display = current_os_display_name();
        assert!(!display.is_empty());

        let mpv_bin = find_mpv_binary();
        assert!(!mpv_bin.as_os_str().is_empty());
    }
}
