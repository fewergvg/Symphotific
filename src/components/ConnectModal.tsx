import { useEffect, useState } from "react";
import { ConnectStatePayload, DevicePlaybackSnapshot } from "../types";
import { formatSampleRate, formatTime } from "../utils";
import {
  Laptop,
  Pause,
  Play,
  RefreshCw,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  Smartphone,
  Volume2,
  Wifi,
  X,
} from "lucide-react";

interface Props {
  open: boolean;
  connectState: ConnectStatePayload | null;
  refreshing: boolean;
  gdriveConnected: boolean;
  onClose: () => void;
  onRefresh: () => Promise<void>;
  onSendCommand: (targetDeviceId: string, action: string, value?: number) => Promise<void>;
  onProbeLan: (hostPort: string, token: string) => Promise<void>;
}

function DeviceRemoteCard({
  device,
  onSendCommand,
}: {
  device: DevicePlaybackSnapshot;
  onSendCommand: (targetDeviceId: string, action: string, value?: number) => Promise<void>;
}) {
  const [livePosMs, setLivePosMs] = useState(device.positionMs);
  const [seekDraft, setSeekDraft] = useState<number | null>(null);
  const [volDraft, setVolDraft] = useState<number | null>(null);

  useEffect(() => {
    setLivePosMs(device.positionMs);
    setSeekDraft(null);
  }, [device.deviceId, device.positionMs, device.updatedAtMs]);

  useEffect(() => {
    setVolDraft(null);
  }, [device.deviceId, device.volume]);

  useEffect(() => {
    if (!device.playing || device.durationMs <= 0) return;
    const startWall = Date.now();
    const basePos = device.positionMs;
    const id = window.setInterval(() => {
      const elapsed = Date.now() - startWall;
      setLivePosMs(Math.min(device.durationMs, basePos + elapsed));
    }, 300);
    return () => window.clearInterval(id);
  }, [device.playing, device.positionMs, device.durationMs, device.updatedAtMs]);

  const ageSec = Math.max(0, Math.round((Date.now() - device.updatedAtMs) / 1000));
  const isFresh = ageSec < 120;
  const shownPos = seekDraft ?? livePosMs;
  const shownVol = volDraft ?? Math.round(device.volume);

  return (
    <div
      style={{
        border: "1px solid var(--border-subtle, rgba(255,255,255,0.08))",
        borderRadius: 16,
        padding: 14,
        background: "var(--surface-2, rgba(255,255,255,0.03))",
        display: "flex",
        flexDirection: "column",
        gap: 10,
      }}
    >
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8 }}>
        <div style={{ display: "flex", alignItems: "center", gap: 10, minWidth: 0 }}>
          {device.platform === "android" ? (
            <Smartphone size={18} color="var(--accent)" />
          ) : (
            <Laptop size={18} color="var(--accent)" />
          )}
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 700, fontSize: 14.5 }}>{device.deviceName || "Linked Device"}</div>
            <div className="track-sub">
              {device.platform.toUpperCase()} • {isFresh ? "Live" : `${Math.max(1, Math.round(ageSec / 60))}m ago`}
              {device.lanUrls.length > 0 ? " • LAN Ready" : " • Cloud Relay"}
            </div>
          </div>
        </div>
        <span className={`badge ${device.playing ? "lossless" : ""}`}>
          {device.playing ? "Playing" : device.paused ? "Paused" : "Idle"}
        </span>
      </div>

      {device.trackTitle ? (
        <div>
          <div style={{ fontWeight: 600, fontSize: 14 }}>{device.trackTitle}</div>
          <div className="track-sub">
            {device.trackArtist || "Unknown Artist"}
            {device.trackAlbum ? ` — ${device.trackAlbum}` : ""}
            {device.format ? ` • ${device.format}` : ""}
            {device.sampleRate ? ` • ${formatSampleRate(device.sampleRate)}` : ""}
          </div>
        </div>
      ) : (
        <div className="track-sub">Nothing currently playing on this device</div>
      )}

      {device.durationMs > 0 && (
        <div>
          <input
            type="range"
            className="m3-slider"
            min={0}
            max={device.durationMs}
            step={500}
            value={Math.min(device.durationMs, shownPos)}
            onChange={(e) => setSeekDraft(Number(e.target.value))}
            onMouseUp={(e) => {
              const target = Number((e.target as HTMLInputElement).value);
              setSeekDraft(null);
              onSendCommand(device.deviceId, "seek", target);
            }}
            onTouchEnd={(e) => {
              const target = Number((e.target as HTMLInputElement).value);
              setSeekDraft(null);
              onSendCommand(device.deviceId, "seek", target);
            }}
          />
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              fontSize: 11.5,
              color: "var(--text-muted)",
              marginTop: 2,
            }}
          >
            <span>{formatTime(shownPos)}</span>
            <span>{formatTime(device.durationMs)}</span>
          </div>
        </div>
      )}

      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, flexWrap: "wrap" }}>
        <div style={{ display: "flex", alignItems: "center", gap: 6 }}>
          <button
            className={`icon-btn sm ${device.shuffle ? "active" : ""}`}
            title="Shuffle"
            onClick={() => onSendCommand(device.deviceId, "toggle_shuffle")}
          >
            <Shuffle size={15} />
          </button>
          <button
            className="icon-btn sm"
            title="Previous"
            onClick={() => onSendCommand(device.deviceId, "prev")}
          >
            <SkipBack size={16} />
          </button>
          <button
            className={`play-btn mini ${device.playing ? "playing" : ""}`}
            title={device.playing ? "Pause" : "Play"}
            onClick={() => onSendCommand(device.deviceId, "toggle_pause")}
          >
            {device.playing ? (
              <Pause size={16} fill="currentColor" />
            ) : (
              <Play size={16} fill="currentColor" style={{ marginLeft: 1 }} />
            )}
          </button>
          <button
            className="icon-btn sm"
            title="Next"
            onClick={() => onSendCommand(device.deviceId, "next")}
          >
            <SkipForward size={16} />
          </button>
          <button
            className={`icon-btn sm ${device.repeatMode !== "off" ? "active" : ""}`}
            title={`Repeat (${device.repeatMode})`}
            onClick={() => onSendCommand(device.deviceId, "cycle_repeat")}
          >
            {device.repeatMode === "one" ? <Repeat1 size={15} /> : <Repeat size={15} />}
          </button>
        </div>

        <div style={{ display: "flex", alignItems: "center", gap: 8, minWidth: 150 }}>
          <Volume2 size={15} color="var(--text-muted)" />
          <input
            type="range"
            className="m3-slider"
            min={0}
            max={100}
            step={1}
            value={shownVol}
            onChange={(e) => setVolDraft(Number(e.target.value))}
            onMouseUp={(e) => {
              const target = Number((e.target as HTMLInputElement).value);
              setVolDraft(null);
              onSendCommand(device.deviceId, "volume", target);
            }}
            onTouchEnd={(e) => {
              const target = Number((e.target as HTMLInputElement).value);
              setVolDraft(null);
              onSendCommand(device.deviceId, "volume", target);
            }}
          />
          <span className="track-sub" style={{ minWidth: 32, textAlign: "right" }}>
            {shownVol}%
          </span>
        </div>
      </div>
    </div>
  );
}

export function ConnectModal({
  open,
  connectState,
  refreshing,
  gdriveConnected,
  onClose,
  onRefresh,
  onSendCommand,
  onProbeLan,
}: Props) {
  const [hostPort, setHostPort] = useState("");
  const [manualToken, setManualToken] = useState("");
  const [probing, setProbing] = useState(false);

  if (!open) return null;

  const local = connectState?.localDevice;
  const remotes = connectState?.devices ?? [];
  const lanUrls = connectState?.lanUrls ?? [];

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet"
        style={{ maxWidth: 640, width: "92vw" }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header">
          <div>
            <div style={{ fontSize: 18, fontWeight: 700, display: "flex", alignItems: "center", gap: 8 }}>
              <Wifi size={18} color="var(--accent)" />
              <span>Symphotific Connect</span>
            </div>
            <div className="track-sub">
              Live playback sync &amp; remote control across your PC and phone
            </div>
          </div>
          <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <button
              className="pill-btn sm"
              disabled={refreshing}
              onClick={() => onRefresh()}
            >
              <RefreshCw size={13} className={refreshing ? "spin" : ""} />
              {refreshing ? "Syncing..." : "Refresh"}
            </button>
            <button className="icon-btn sm" onClick={onClose}>
              <X size={16} />
            </button>
          </div>
        </div>

        <div style={{ display: "flex", flexDirection: "column", gap: 12, maxHeight: "65vh", overflowY: "auto" }}>
          {/* This PC info */}
          <div
            style={{
              padding: 12,
              borderRadius: 14,
              background: "var(--accent-soft, rgba(124,134,255,0.12))",
              display: "flex",
              flexDirection: "column",
              gap: 4,
            }}
          >
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8 }}>
              <span style={{ fontWeight: 700, fontSize: 13.5 }}>
                This Device: {local?.deviceName || "Linux Desktop"}
              </span>
              <span className={`badge ${gdriveConnected ? "lossless" : ""}`}>
                {gdriveConnected ? "Cloud Relay Linked" : "LAN Only"}
              </span>
            </div>
            <div className="track-sub" style={{ whiteSpace: "normal" }}>
              {lanUrls.length > 0
                ? `Direct Wi-Fi control active on ${lanUrls.join(", ")}`
                : "Waiting for local Wi-Fi/LAN address..."}
            </div>
            {connectState?.token && (
              <div className="track-sub">
                Link Token: <code>{connectState.token.slice(0, 12)}…</code>{" "}
                {gdriveConnected ? "(auto-synced to your signed-in devices)" : ""}
              </div>
            )}
          </div>

          {remotes.length === 0 ? (
            <div
              style={{
                padding: 20,
                borderRadius: 14,
                border: "1px dashed var(--border-subtle, rgba(255,255,255,0.12))",
                textAlign: "center",
              }}
            >
              <div style={{ fontWeight: 600, fontSize: 14 }}>No other Symphotific devices online yet</div>
              <div className="track-sub" style={{ whiteSpace: "normal", marginTop: 6, lineHeight: 1.45 }}>
                Sign in to the same Google account on your Symphotific Android phone (or open the phone app on the same Wi-Fi) to control this PC from your phone and vice versa.
              </div>
            </div>
          ) : (
            remotes.map((dev) => (
              <DeviceRemoteCard
                key={dev.deviceId}
                device={dev}
                onSendCommand={onSendCommand}
              />
            ))
          )}

          <details style={{ marginTop: 4 }}>
            <summary className="track-sub" style={{ cursor: "pointer", fontWeight: 600 }}>
              Manual Direct Wi-Fi Connect (Optional)
            </summary>
            <div style={{ display: "flex", gap: 8, marginTop: 8, flexWrap: "wrap" }}>
              <input
                className="lastfm-input"
                style={{ flex: 1, minWidth: 160 }}
                placeholder="Host:Port (e.g. 192.168.1.40:17892)"
                value={hostPort}
                onChange={(e) => setHostPort(e.target.value)}
              />
              <input
                className="lastfm-input"
                style={{ flex: 1, minWidth: 140 }}
                placeholder="Token (optional if linked)"
                value={manualToken}
                onChange={(e) => setManualToken(e.target.value)}
              />
              <button
                className="pill-btn primary sm"
                disabled={probing || !hostPort.trim()}
                onClick={async () => {
                  setProbing(true);
                  try {
                    await onProbeLan(hostPort, manualToken);
                    setHostPort("");
                  } finally {
                    setProbing(false);
                  }
                }}
              >
                {probing ? "Connecting..." : "Add Device"}
              </button>
            </div>
          </details>
        </div>

        <div className="modal-footer">
          <button className="pill-btn" onClick={onClose}>
            Close
          </button>
        </div>
      </div>
    </div>
  );
}
