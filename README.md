# HA Kiosk

A deliberately tiny Android WebView home-screen app for displaying a single
Home Assistant dashboard full-screen on old tablets and picture frames.
No native libraries, no backend account, and no dependencies beyond the
system WebView. The APK is about 45 KB.

Developed and tested on a repurposed picture frame (Rockchip RK3126,
Android 6.0.1 / API 23, 1280x800 panel, 1 GiB RAM), but it works on any
Android 6.0+ device with a reasonably modern WebView (107+ recommended for
current Home Assistant frontends).

Highlights:

- Full-screen, menu-free Home Assistant dashboard with fit-to-screen
  scaling, text-size scaling, and background-colour matching.
- Scheduled auto-dim with touch-to-undim.
- Optional built-in Frigate camera modes, including a native RTSP viewer
  that bypasses the WebView entirely.
- Every setting exposed over a LAN REST API and an MCP (Model Context
  Protocol) server, so the display can be managed by curl, automations,
  or an AI agent.

## Features

- **First-run setup by URL.** On first launch a settings screen asks for
  the dashboard URL, for example
  `http://homeassistant.local:8123/lovelace/dashboard`. It is stored and
  the dashboard opens full-screen (immersive, landscape-locked, optional
  keep-screen-on). Long-pressing the dashboard (or pressing Menu) reopens
  settings at any time.
- **Home app + boot.** The main activity declares `MAIN` + `HOME` +
  `LAUNCHER` (singleTask) and a `BOOT_COMPLETED` receiver starts it, so it
  can be the device home screen.
- **Home Assistant menus hidden by default.** CSS/JS is injected into the
  HA frontend (sidebar collapsed via `--ha-sidebar-width: 0px`, header and
  tabs hidden), `?kiosk` is appended to the URL (used by the HA kiosk-mode
  integration when installed, ignored otherwise), and WebView scrollbars
  are hidden. A toggle turns menu hiding off.
- **Fit, centre, and text scaling.** The Lovelace view is centred
  (vertically and horizontally) and a fit pass measures the dashboard card
  and applies a CSS zoom so the whole dashboard fits the screen. Card
  paddings/gaps are tightened in the card's shadow DOM to reclaim space,
  and a text-scale percent setting (default 140%) scales the HA root font
  size proportionally.
- **Background matching.** The window/WebView background is painted with
  the dashboard's own colours so loading flashes and letterboxing blend
  in. In Auto mode the app detects the Lovelace panel colour and writes it
  back as HA's app background, so strips around the dashboard take the
  panel colour exactly, at any theme. Manual mode uses a fixed hex colour
  (default `#282A28`). Dashboard cards are squared off (border-radius 0)
  so corners are seamless.
- **Scheduled auto-dim.** Optional night dimming on the device clock:
  start/end times (defaults 22:00-07:00, overnight windows supported), a
  brightness percent slider (0-99, default 20) applied as a window
  brightness override, and touch-to-undim with a configurable stay-awake
  period (default 30 seconds) before re-dimming.
- **Resilience.** Main-frame load errors show a plain retry message on the
  matching background and reload every 5 seconds until HA (or the network)
  is back. At launch the app waits for connectivity before the first load
  instead of stranding itself on a browser error page. If a load lands on
  the HA login page while a stored session token is present (a known
  boot-time auth race), the app reloads a few times so the session can
  recover without manual login. An optional periodic reload (minutes) is
  available for stale sessions.
- **WebView cache control.** `default`, `no-cache`, or
  `cache-else-network` (see Settings). Live dashboard data rides the HA
  websocket, so cache mode does not affect data freshness - it only
  controls HTTP asset caching. `no-cache` is the recovery lever for a
  stale-looking dashboard after an HA/card update that did not bump a
  resource version.
- **Built-in Frigate camera modes (optional).** Instead of the dashboard
  URL, the app can show cameras: a live WebRTC sub-stream grid, JPEG
  snapshot polling at 1 fps, Frigate Birdseye as a single composite
  stream, or a native RTSP viewer (below). Web-mode signaling is proxied
  same-origin by the app's own server, so no extra hosting or CORS setup
  is needed. See [Camera modes](#camera-modes).
- **Native camera mode.** `cam_mode=native` bypasses the WebView entirely:
  a native activity decodes Frigate's RTSP restreams (port 8554) with
  Android MediaPlayer straight to SurfaceViews. On the reference hardware
  this used roughly a third of one CPU core for three simultaneous
  streams, versus saturating all cores in Chromium - frames never pass
  through the browser's texture pipeline.
- **Web-based configuration.** A phone-friendly setup page at `/setup`
  edits every setting from the browser, with a QR code for first-run
  configuration (shown automatically on first launch, and from Settings
  via "Show QR code / web setup" at any time).
- **LAN REST API and MCP server.** All settings can be read and changed
  over the local network, by curl or by any MCP client. This is the
  primary way automations and agents manage the display. See
  [LAN REST API](#lan-rest-api) and [MCP server](#mcp-server).

## Requirements

- Android 6.0.1 (API 23) or newer, ARMv7 or ARM64 device.
- A reasonably current system WebView (107+ recommended). Older WebViews
  cannot render current Home Assistant frontends properly; updating the
  WebView provider is outside this app's control. Note that newer WebViews
  with the WebCodecs API require newer Android versions than 6.0, which is
  why the native camera mode exists.
- Network access from the device to Home Assistant over your LAN.
- For the LAN API/MCP server and camera modes: the device must be
  reachable on your LAN (TCP port 8765; Frigate RTSP on 8554 for native
  camera mode).
- For the web camera modes: a Frigate server with go2rtc streams.

## Install

    adb install -r HaKiosk.apk
    adb shell am start -n com.frameo.hakiosk/com.frameo.hakiosk.MainActivity

On first launch the setup screen opens. Enter your dashboard URL and tap
**Save and open dashboard**. Log in to Home Assistant in the WebView
(including any two-factor prompt) and tick "Keep me logged in" so the
session persists.

### Web setup (first run and phone configuration)

On first launch (no dashboard URL saved yet) the app opens its web setup
page instead of the native form. The same page is available at any time
from Settings (**Show QR code / web setup**) and at
`http://<device-ip>:8765/setup` from any browser on your LAN. Scan the QR
code with your phone to open it there. The page edits every setting
through the REST API; on first run, saving a dashboard URL automatically
opens the dashboard on the device. If an API token is set on the device,
enter it in the page's API token field first (kept only in that browser
tab).

![Web setup page with QR code on the device](docs/images/setup-web.png)

![Web setup page on a phone](docs/images/setup-mobile.png)

The native settings screen remains available (long-press the dashboard,
or press Menu) and includes a Web setup section with the LAN URL:

![Native settings with web setup section](docs/images/settings-native.png)

To make it the home app, set it as the default home/launcher app using
your device's normal method (for example, launch it, press Home, and
choose HA Kiosk, or use your ROM's default-apps settings).

To enable wireless ADB for managing the device without USB (optional,
needs one USB session to switch adbd on):

    adb tcpip 5555
    adb connect <device-ip>:5555

Add `adb shell su -c 'setprop persist.adb.tcp.port 5555'` before restarting
adbd if you want wireless ADB to survive reboots. Be aware this grants
shell access to anyone who can reach the device on your network.

## Settings reference

All settings are stored in SharedPreferences (`ha_kiosk`), editable in the
in-app settings screen (long-press the dashboard, or press Menu), and
exposed identically over the REST API and MCP tools.

| Key | Type | Default | Meaning |
|---|---|---|---|
| `url` | string | (required) | Dashboard URL to load full-screen |
| `bg_mode` | `auto` \| `manual` | `auto` | Background colour source |
| `bg_hex` | string | `#282A28` | Manual background hex colour |
| `bg_detected` | string | `#282A28` (initial) | Last auto-detected panel colour (read-only in practice) |
| `keep_screen_on` | boolean | `true` | Keep the screen on while the dashboard is shown |
| `hide_menus` | boolean | `true` | Hide HA sidebar/header and append `?kiosk` to the URL |
| `center_content` | boolean | `true` | Fit dashboard to screen, centre it, tighten card spacing, apply text scaling |
| `allow_media` | boolean | `false` | Allow camera/microphone permission requests from the page |
| `debug_webview` | boolean | `false` | Enable WebView remote debugging over USB/ADB (diagnostics only; keep off normally) |
| `reload_minutes` | integer >= 0 | `0` | Periodic page reload interval minutes (0 = off) |
| `text_scale` | integer 50-300 | `140` | Text size percent relative to HA defaults (100 = HA default) |
| `dim_enabled` | boolean | `true` | Enable scheduled auto-dim |
| `dim_start` | `HH:mm` | `22:00` | Dim window start (device local clock) |
| `dim_end` | `HH:mm` | `07:00` | Dim window end (device local clock; overnight windows supported) |
| `dim_pct` | integer 0-99 | `20` | Brightness percent while dimmed (window brightness override) |
| `awake_seconds` | integer 1-3600 | `30` | Seconds to stay undimmed after a touch before re-dimming |
| `api_token` | string | (blank) | Optional bearer token required by the LAN API/MCP (blank = open on your LAN) |
| `cam_mode` | `off` \| `webrtc` \| `snapshot` \| `birdseye` \| `native` | `off` | Camera display mode; web modes load the app's own `/cam` page instead of `url`, `native` shows the native RTSP viewer |
| `frigate_url` | string | (blank) | Frigate base URL for camera modes, e.g. `http://frigate.local:5000` |
| `cameras` | string | (blank) | Comma-separated camera names for webrtc/snapshot/native modes, e.g. `front_door,driveway,backyard` |
| `cache_mode` | `default` \| `no-cache` \| `cache-else-network` | `default` | WebView HTTP cache behaviour. `default` uses normal HTTP caching (fastest loads; Home Assistant assets are versioned and live data rides the websocket). `no-cache` never uses the cache - use it if the dashboard looks stale after a Home Assistant or card update that didn't bump a version. `cache-else-network` serves cache first. Changes reload the page |
| `api_enabled` | boolean | `true` | LAN API/MCP server on port 8765 (also serves the web setup page and web camera modes). Turn off to close the port entirely; re-enable in native settings |
| `custom_js` | string (JavaScript, max 32768 chars) | built-in script | Kiosk JavaScript injected into the HA frontend (menu hiding, fit/centre, background matching, pill/row sync). The built-in script is shown by default in the settings/web-setup editors; edit it only if required (e.g. your HA frontend or card DOM changed), or clear it to restore the built-in. Your version runs *instead of* the built-in, with `HIDE`, `CENTER` and `TEXT_SCALE` variables predefined. Invalid JS only disables these tweaks - the dashboard still loads |

Notes:

- Dim times use the **device clock**. Set the device timezone correctly
  first (Settings, Date & time), or the schedule will be offset.
- Dimming is a per-window brightness override. Screenshots and most screen
  captures do not show the dimmed level; use the status endpoint to check.
- Changing `url`, `cam_mode`, `frigate_url` or `cameras` loads the new page
  (or the camera page/viewer). Changing `bg_mode`, `bg_hex`, `hide_menus`,
  `center_content`, `text_scale` or `cache_mode` reloads the page. Other
  changes (dim schedule, keep-screen-on, API token) apply immediately.
- `debug_webview` only takes effect on the next app start.

## LAN REST API

Base URL: `http://<device-ip>:8765` (port 8765, plain HTTP on your LAN).

If an API token is set, send it as `Authorization: Bearer <token>` (a
`?token=<token>` query parameter is also accepted). With no token set the
API is open to anyone who can reach the device on your network - see
[Security](#security-considerations). Requests from the device itself
(loopback - the built-in camera page running in its own WebView) are
trusted without a token so the camera page works even when a token is set
for LAN callers; LAN callers always need the token.

| Endpoint | Method | Description |
|---|---|---|
| `/api/settings` | GET | All current settings as JSON |
| `/api/settings` | POST | Update any subset of settings (JSON object with the keys from the settings table). URL/camera changes load the new page; visual/cache changes reload it. Returns the full updated settings, or 400 on invalid values (bad times/colours/modes, empty URL) |
| `/api/status` | GET | `{package, version, cam_mode, loaded_url, saved_url, brightness, dimmed_now, in_dim_window, api_port}` |
| `/api/reload` | POST | Reload the current page |
| `/setup` | GET | Web configuration page (all settings, phone-friendly; QR code at the top encodes this URL) |
| `/setup/qr.bmp` | GET | QR code image (BMP) encoding the setup page's LAN URL |
| `/cam` | GET | Built-in camera page (used when `cam_mode` is a web mode; also openable in a browser) |
| `/cam/streams` | GET | Proxies Frigate's go2rtc stream list (`/api/go2rtc/streams`) - used by the camera page |
| `/cam/webrtc` | POST | Proxies WHEP signaling to Frigate (`/api/go2rtc/webrtc?src=...`, SDP in/out) - used by the camera page |
| `/mcp` | POST | MCP endpoint (below) |

Examples:

    # Read all settings
    curl http://<device-ip>:8765/api/settings

    # Change the dim schedule and brightness
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"dim_start":"21:30","dim_end":"06:30","dim_pct":15}' \
      http://<device-ip>:8765/api/settings

    # Point the display at a different dashboard and reload
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"url":"http://homeassistant.local:8123/lovelace/tablet"}' \
      http://<device-ip>:8765/api/settings
    curl -X POST http://<device-ip>:8765/api/reload

    # Check dim state / loaded page
    curl http://<device-ip>:8765/api/status

    # Force uncached loads (stale dashboard recovery), then restore
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"cache_mode":"no-cache"}' http://<device-ip>:8765/api/settings
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"cache_mode":"default"}' http://<device-ip>:8765/api/settings

With a token configured, add `-H "Authorization: Bearer <token>"` to every
request (or append `?token=<token>`).

`brightness` in `/api/status` is the currently applied window brightness:
`-1` means system brightness (not dimmed), otherwise the dim fraction
(e.g. `0.2`). `dimmed_now` and `in_dim_window` reflect the schedule at the
current device time.

## MCP server

The same port serves a Model Context Protocol endpoint over HTTP at
`POST /mcp` (JSON-RPC 2.0, protocol version `2024-11-05`, tools only).
Auth works the same as the REST API (bearer header or `?token=`) and is
required on every request including `initialize` when a token is set.

Tools:

| Tool | Arguments | Description |
|---|---|---|
| `ha_kiosk_get_settings` | none | Get all current settings as JSON |
| `ha_kiosk_set_settings` | `{settings: {...}}` (or flat keys) | Update any subset of settings using the same keys/validation as the REST API; omitted keys are unchanged. Returns the full updated settings, or an error result on invalid values |
| `ha_kiosk_set_url` | `{url}` | Set the dashboard URL and reload |
| `ha_kiosk_reload` | none | Reload the currently displayed page |
| `ha_kiosk_get_status` | none | Loaded URL, version, camera mode, brightness and dim state |

The `ha_kiosk_set_settings` schema properties are exactly the settings
table above (`url`, `bg_mode`, `bg_hex`, `keep_screen_on`, `hide_menus`,
`center_content`, `allow_media`, `debug_webview`, `reload_minutes`,
`text_scale`, `dim_enabled`, `dim_start`, `dim_end`, `dim_pct`,
`awake_seconds`, `api_token`, `cam_mode`, `frigate_url`, `cameras`,
`cache_mode`). Example: set dim to 10% from 22:00 to 07:00:

    {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{
      "name":"ha_kiosk_set_settings",
      "arguments":{"settings":{"dim_enabled":true,"dim_start":"22:00",
                               "dim_end":"07:00","dim_pct":10}}}}

Example client configuration (Claude Code / generic MCP HTTP clients):

```json
{
  "mcpServers": {
    "ha-kiosk": {
      "type": "http",
      "url": "http://<device-ip>:8765/mcp",
      "headers": { "Authorization": "Bearer YOUR_TOKEN" }
    }
  }
}
```

OpenCode (v2) configuration example, added under `mcp.servers` in
`~/.config/opencode/opencode.json`:

```json
"ha-kiosk": {
  "type": "remote",
  "url": "http://<device-ip>:8765/mcp",
  "disabled": false
}
```

Add an `"Authorization": "Bearer <token>"` entry under `headers` if you
set an API token on the device. Verify with `opencode mcp list` (should
report `ha-kiosk connected`), then start a new OpenCode session so the
tools load - they appear as `ha_kiosk_get_settings`, `ha_kiosk_set_settings`,
`ha_kiosk_set_url`, `ha_kiosk_reload` and `ha_kiosk_get_status`. Note the
URL uses the device's LAN IP: give the device a DHCP reservation so the
address stays stable.

Example raw calls:

    curl -X POST -H 'Content-Type: application/json' \
      -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"me","version":"1.0"}}}' \
      http://<device-ip>:8765/mcp
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"ha_kiosk_get_status","arguments":{}}}' \
      http://<device-ip>:8765/mcp
    curl -X POST -H 'Content-Type: application/json' \
      -d '{"jsonrpc":"2.0","id":3,"method":"tools/list"}' \
      http://<device-ip>:8765/mcp

Limitations: HTTP (streamable) transport only - no stdio mode, no
prompts/resources/sampling. Notifications are accepted and ignored.

## For AI agents: automatic setup

If you are an AI agent asked to set up HA Kiosk on a device:

1. **Locate the device.** With ADB: `adb devices` (USB) or
   `adb connect <device-ip>:5555` (wireless, if enabled). Without ADB,
   poll `http://<device-ip>:8765/api/status` until it answers. Ask the
   user for the device IP if you do not know it.
2. **Read current state.** `GET /api/settings` and `GET /api/status`
   (include `Authorization: Bearer <token>` if a token is set; ask the
   user for it - never guess or invent one).
3. **Ask the user for the dashboard URL** (required). A typical value is
   `http://homeassistant.local:8123/lovelace/<view>`. Note: Android 6
   devices cannot resolve `.local` names - if the loaded page errors,
   retry with the Home Assistant IP form `http://<ha-ip>:8123/...`.
4. **Optional questions** (defaults are fine): set an API token?
   (recommended), Frigate URL + cameras + camera mode, dim schedule,
   text scale, cache mode.
5. **Apply** with `POST /api/settings` (or the MCP tools
   `ha_kiosk_set_url` / `ha_kiosk_set_settings`), e.g.
   `{"url": "http://<ha-ip>:8123/lovelace/tablet"}`.
6. **Verify.** Wait 20-40 seconds on slow devices, then confirm
   `GET /api/status` shows the expected `loaded_url`. With ADB, take a
   screenshot (`adb shell screencap -p /data/local/tmp/screen.png` then
   `adb pull`) to confirm visually.
7. **Report back**: device IP, dashboard URL set, camera mode, and
   whether an API token is configured (never print the token value).

The Home Assistant login itself (username, password, two-factor) must
always be completed by the user on the device touchscreen - never ask
for, handle, or transmit Home Assistant credentials.

No agent/network access? Hand the user the fallback: on the device,
open Settings -> **Show QR code / web setup** (or just launch the app -
first run opens it automatically), scan the QR code with a phone, fill
in the form, and tap **Save settings**.

## Camera modes

Set `frigate_url` and `cameras` (comma-separated camera names as defined
in Frigate), then choose `cam_mode`. The display loads the built-in page
(web modes) or the native viewer instead of the dashboard URL; set
`cam_mode` back to `off` to return to the dashboard. All of this is also
controllable via the API/MCP above, e.g.:

    curl -X POST -H 'Content-Type: application/json' \
      -d '{"cam_mode":"webrtc","frigate_url":"http://frigate.local:5000","cameras":"front_door,driveway,backyard"}' \
      http://<device-ip>:8765/api/settings

Modes:

- **`webrtc`** - live grid of go2rtc streams over WHEP. For each camera
  name the page prefers the `<name>_sub` stream when present in Frigate's
  stream list, falling back to `<name>`. Use sub streams on weak
  hardware: measured on the reference RK3126 frame, one 640x480 sub
  stream presented ~16.7 fps, two ~8 fps each, three 2-5 fps each
  (decode-bound). A single 1080p main stream managed ~7 fps.
- **`snapshot`** - polls Frigate's `/api/<camera>/latest.jpg` once per
  second per tile (staggered). Near-zero decode cost; the right steady
  state for a 3+ camera wall grid on weak hardware. A trailing `_sub` in
  camera names is stripped for the snapshot endpoint.
- **`birdseye`** - plays Frigate's single composite Birdseye stream
  (`src=birdseye`) as one video. Requires Birdseye restream enabled in
  Frigate (`birdseye.restream: true`) so go2rtc exposes the stream.
  Measured ~5 fps presenting all three cameras in one 720p decode.
- **`native`** - native RTSP viewer (no WebView): streams are taken from
  Frigate's RTSP restream server on port 8554
  (`rtsp://<frigate-host>:8554/<stream>`, `<name>_sub` preferred with
  fallback to `<name>`; `birdseye` camera name plays the Birdseye stream).
  Tiles auto-retry on errors. Long-press opens settings; Back exits
  native mode back to the dashboard. Auto-dim works as elsewhere. Note
  the WebView is still created behind it in this version, so process
  memory stays WebView-sized even though CPU drops sharply.

Practical guidance from measurement (RK3126-class hardware): prefer
`snapshot` for multi-camera grids, `webrtc` sub streams for one or two
cameras, `native` when you need smooth multi-camera motion, and avoid
MSE/live main streams on weak WebViews (measured far slower). For
smoother multi-stream motion, lower sub-stream fps/resolution at the
camera, or transcode server-side (e.g. go2rtc ffmpeg producers scaling
to 320x240 at 5-8 fps, which measured ~6-7 fps per camera for three
streams). No audio is requested in web modes.

## Security considerations

- The REST API and MCP endpoint can change the dashboard URL and every
  setting, including pointing the display at any page you choose. Treat
  the API token (when set) like a Home Assistant admin credential for
  this device: anyone holding it has full control of the frame's display.
- With no token set, anyone who can reach the device on your LAN has that
  control. Only run it tokenless on a trusted home LAN, and set a token
  (Settings, "LAN API/MCP token") otherwise. Tokens are stored in plain
  text in the app's preferences on the device.
- Requests from the device itself (loopback - the built-in camera page
  running in its own WebView) are trusted without a token so the camera
  page works even when a token is set. LAN callers still need the token
  for every endpoint, including the camera signaling proxy routes.
- The API is plain HTTP. Do not expose port 8765 beyond your LAN, and do
  not port-forward it.
- `debug_webview` exposes full WebView remote debugging over ADB/USB
  (page inspection and JavaScript execution). Leave it off unless you are
  actively diagnosing.
- The app stores no Home Assistant password. Your HA session lives in the
  WebView's own storage as it would in any browser. The API token above is
  separate from any Home Assistant token and is not a HA credential.
- Camera/microphone access from web pages is denied unless explicitly
  enabled in settings. Geolocation is always denied.
- If you enable wireless ADB (`adb tcpip`), anyone on your LAN can obtain
  a shell on the device. Only do so on a trusted network.

## Build

Requirements: a JDK and the Android SDK (platforms/android-36 and
build-tools 36.0.0 used for the reference build). No Gradle and no
third-party dependencies: `build.sh` compiles with `javac`, dexes with
`d8`, packages with `aapt`, aligns with `zipalign` and signs with
`apksigner`.

    ./build.sh        # produces HaKiosk.apk (version from AndroidManifest.xml)
    adb install -r HaKiosk.apk

Signing uses a throwaway debug keystore generated on first build
(`debug.keystore`, password `android`). Android requires the same
signature to update an installed app in place, so **keep your keystore**
if you want `install -r` updates with settings/session preserved. The
keystore is gitignored - never commit it. Note that builds signed with
different keys cannot update each other in place; switching signing keys
requires uninstalling first (and a fresh Home Assistant login).

### Release builds

    ./build.sh release

Produces `HaKiosk-release.apk` signed with your release key when one is
configured, otherwise an unsigned `HaKiosk-release-unsigned.apk` you can
sign yourself. Configure signing either with environment variables:

    keytool -genkeypair -keystore release.keystore -alias ha-kiosk \
      -keyalg RSA -keysize 2048 -validity 10000
    RELEASE_KEYSTORE=release.keystore \
    RELEASE_STORE_PASSWORD='...' \
    RELEASE_KEY_ALIAS=ha-kiosk \
    ./build.sh release

or with a `release.properties` file next to `build.sh` (gitignored, never
commit it or the keystore):

    RELEASE_KEYSTORE=release.keystore
    RELEASE_STORE_PASSWORD=...
    RELEASE_KEY_ALIAS=ha-kiosk

`RELEASE_KEY_PASSWORD` is optional if your key password differs from the
keystore password. Signed release output is verified with `apksigner
verify` as part of the build.

## Project layout

    AndroidManifest.xml          app declaration (HOME/LAUNCHER, boot receiver)
    build.sh                     no-Gradle build (javac + d8 + aapt + apksigner)
    src/com/frameo/hakiosk/
      MainActivity.java          WebView dashboard, kiosk JS injection, dimming,
                                 background matching, settings API callbacks
      NativeCamActivity.java     native RTSP/MediaPlayer camera viewer
      SettingsActivity.java      setup/settings form
      MiniServer.java            LAN REST API + MCP server + camera page/proxies
      BootReceiver.java          starts MainActivity on BOOT_COMPLETED
    res/values/strings.xml       app name

## Limitations

- One dashboard URL only (no multi-view switching logic of its own; use
  Home Assistant views/tabs inside the dashboard if you need them, bearing
  in mind `hide_menus` also hides the header tabs - navigation then happens
  via cards/links inside your dashboard).
- Menu hiding, fitting and background matching rely on the current Home
  Assistant frontend DOM structure (`home-assistant-main`, `ha-drawer`,
  `hui-root` shadow roots and the dashboard card's shadow DOM). If a future
  HA frontend or card update changes those structures, injections degrade
  gracefully to a plain fullscreen WebView (menus may reappear) rather
  than breaking the display.
- Dimming is a window brightness override, not backlight control; other
  system dialogs are unaffected.
- The API/MCP server is HTTP/1.1 with one request per connection -
  deliberately minimal, intended for LAN automation and agents, not the
  public internet.
- Native camera mode assumes Frigate's default RTSP restream port (8554)
  on the configured `frigate_url` host.

## Troubleshooting: menus, layout or hiding not working

The menu hiding, fit/centre scaling and background matching are done by
JavaScript/CSS injected into Home Assistant's shadow DOM (the built-in
script is `JS_KIOSK_BODY` in `src/com/frameo/hakiosk/MainActivity.java`).
If a Home Assistant frontend or card update changes element names, the
injections can miss their targets. Work through this in order:

1. **Basics first.** Confirm `hide_menus` and `center_content` are on,
   reload the page (web setup -> Reload dashboard, or
   `POST /api/reload`), and confirm `custom_js` is empty (built-in
   active). If the page looks stale after an HA/card update, temporarily
   set `cache_mode` to `no-cache`, reload, then set it back.
2. **Inspect the new DOM.** Enable `debug_webview`, restart the app, then
   connect Chrome via `chrome://inspect` (USB) or forward the devtools
   socket over ADB (`adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>`,
   socket name from `cat /proc/net/unix | grep devtools`). Look in the
   `home-assistant-main`, `ha-drawer`, `hui-root` and dashboard-card
   shadow roots for the elements that changed name/class/structure.
3. **Edit the script.** Open Settings (`custom_js` field, prefilled with
   the built-in code) or the web setup page's Kiosk JavaScript textarea,
   adjust the relevant section, and save:
   - Sidebar still visible: the `SIDEBAR_CSS` block (drawer selectors,
     `--ha-sidebar-width` variables).
   - Header/tabs still visible: the `HEADER_CSS` block (`app-header`,
     `#view` rules).
   - Card padding/radius/wrong fit: the `CARD_CSS` block and the fit
     pass in `applyKiosk()` (it measures the `.card` element and sets
     document zoom; background detection walks shadow roots for the
     first large solid-background element).
   Keep the `if(HIDE)` / `if(CENTER)` conditionals intact so the
   settings toggles keep working, and keep a copy of the built-in text
   (it is also in `MainActivity.java` in this repo) before experimenting.
4. **Recover fast.** Clear the `custom_js` field and save to restore the
   built-in script exactly. Invalid JavaScript only disables these
   tweaks - the dashboard itself still loads as a plain WebView page.

## Disclaimer

HA Kiosk is an independent open-source project and is not affiliated
with or endorsed by Home Assistant, Nabu Casa, Frameo, Frigate, or any
hardware manufacturer mentioned in this document. All trademarks belong
to their respective owners.

This software is provided "as is", without warranty of any kind, express
or implied. Use it at your own risk: you are responsible for securing
your own network (in particular the LAN API token), for backing up your
signing keys, and for anything your display shows.

Development note: substantial parts of this project - code, documentation
and test iterations - were drafted with AI assistance and then installed,
tested and verified on real hardware by the maintainer. Treat it as you
would any contribution: review before relying on it.

Third-party notices: QR code generation uses the QR Code generator
library by Project Nayuki (MIT License; see the copyright headers in
`src/io/nayuki/qrcodegen/`).

## License

MIT - see `LICENSE`.
