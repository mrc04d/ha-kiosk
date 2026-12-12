package com.frameo.hakiosk;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import io.nayuki.qrcodegen.QrCode;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minimal LAN HTTP server exposing the HA Kiosk REST API and an MCP
 * (Model Context Protocol) endpoint over plain HTTP. No third-party
 * dependencies. Optional bearer-token auth via the api_token setting.
 */
public class MiniServer {
    public static final int PORT = 8765;

    public interface Callback {
        JSONObject getSettings();
        boolean updateSettings(JSONObject patch);
        void reloadPage();
        JSONObject getStatus();
        String getApiToken();
    }

    private final Callback callback;
    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private ExecutorService pool;

    public MiniServer(Callback callback) {
        this.callback = callback;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        pool = Executors.newCachedThreadPool();
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                listenLoop();
            }
        });
        t.setDaemon(true);
        t.start();
    }

    public synchronized void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {
        }
        if (pool != null) pool.shutdownNow();
    }

    private void listenLoop() {
        try {
            serverSocket = new ServerSocket(PORT);
        } catch (Exception e) {
            running = false;
            return;
        }
        while (running) {
            try {
                final Socket socket = serverSocket.accept();
                pool.execute(new Runnable() {
                    @Override public void run() {
                        handle(socket);
                    }
                });
            } catch (Exception e) {
                if (!running) break;
            }
        }
    }

    private void handle(Socket socket) {
        try {
            InputStream in = socket.getInputStream();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            String requestLine = reader.readLine();
            if (requestLine == null) {
                socket.close();
                return;
            }
            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String path = parts.length > 1 ? parts[1] : "/";
            String authorization = null;
            int contentLength = 0;
            String header;
            while ((header = reader.readLine()) != null && !header.isEmpty()) {
                int colon = header.indexOf(':');
                if (colon > 0) {
                    String name = header.substring(0, colon).trim().toLowerCase();
                    String value = header.substring(colon + 1).trim();
                    if ("authorization".equals(name)) authorization = value;
                    if ("content-length".equals(name)) {
                        try {
                            contentLength = Integer.parseInt(value);
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            String body = "";
            if (contentLength > 0) {
                char[] buf = new char[contentLength];
                int read = 0;
                while (read < contentLength) {
                    int n = reader.read(buf, read, contentLength - read);
                    if (n < 0) break;
                    read += n;
                }
                body = new String(buf, 0, read);
            }
            String route = path.split("\\?")[0];
            if (!authorized(socket, authorization, path)) {
                respond(socket, 401, jsonError("unauthorized"));
                return;
            }
            if ("GET".equals(method) && "/api/settings".equals(route)) {
                respond(socket, 200, callback.getSettings().toString());
            } else if ("POST".equals(method) && "/api/settings".equals(route)) {
                JSONObject patch = new JSONObject(body);
                boolean ok = callback.updateSettings(patch);
                if (ok) {
                    respond(socket, 200, callback.getSettings().toString());
                } else {
                    respond(socket, 400, jsonError("invalid settings"));
                }
            } else if ("GET".equals(method) && "/api/status".equals(route)) {
                JSONObject st = callback.getStatus();
                try { st.put("setup_url", setupUrl()); } catch (Exception ignored) {
                }
                respond(socket, 200, st.toString());
            } else if ("POST".equals(method) && "/api/reload".equals(route)) {
                callback.reloadPage();
                respond(socket, 200, "{\"ok\":true}");
            } else if ("POST".equals(method) && "/mcp".equals(route)) {
                handleMcp(socket, body);
            } else if ("GET".equals(method) && ("/cam".equals(route) || "/cam.html".equals(route))) {
                respondWithType(socket, 200, CAM_HTML, "text/html; charset=utf-8");
            } else if ("GET".equals(method) && "/cam/streams".equals(route)) {
                proxyFrigate(socket, "/api/go2rtc/streams", "GET", null, "application/json");
            } else if ("POST".equals(method) && "/cam/webrtc".equals(route)) {
                String query = path.length() > route.length() ? path.substring(route.length()) : "";
                proxyFrigate(socket, "/api/go2rtc/webrtc" + query, "POST", body, "application/sdp");
            } else if ("GET".equals(method) && ("/setup".equals(route) || "/setup.html".equals(route))) {
                respondWithType(socket, 200, SETUP_HTML, "text/html; charset=utf-8");
            } else if ("GET".equals(method) && "/setup/qr.bmp".equals(route)) {
                respondBytes(socket, 200, qrBmp(), "image/bmp");
            } else {
                respond(socket, 404, jsonError("not found"));
            }
        } catch (Exception e) {
            try {
                respond(socket, 500, jsonError("error: " + e.getMessage()));
            } catch (Exception ignored) {
            }
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private boolean authorized(Socket socket, String authorization, String path) {
        // Requests from this device itself (the built-in camera page in the
        // WebView) are trusted without a token; the token protects LAN callers.
        try {
            if (socket.getInetAddress() != null && socket.getInetAddress().isLoopbackAddress()) {
                return true;
            }
        } catch (Exception ignored) {
        }
        String expected = callback.getApiToken();
        if (expected == null || expected.isEmpty()) return true;
        if (authorization != null && authorization.startsWith("Bearer ")
                && authorization.substring(7).trim().equals(expected)) {
            return true;
        }
        int q = path.indexOf('?');
        if (q >= 0) {
            String query = path.substring(q + 1);
            for (String pair : query.split("&")) {
                if (pair.startsWith("token=") && pair.substring(6).equals(expected)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Built-in camera page served at /cam when a camera mode is enabled.
    // Reads frigate_url/cameras/cam_mode from /api/settings and uses the
    // same-origin /cam/webrtc and /cam/streams proxies above, so no CORS
    // or mixed-origin issues arise in the WebView.
    private static final String CAM_HTML =
            "<!DOCTYPE html>\n"
            + "<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>\n"
            + "<title>HA Kiosk cameras</title>\n"
            + "<style>\n"
            + "* { box-sizing: border-box; margin: 0; }\n"
            + "html,body { height: 100%; background: #000; }\n"
            + "#grid { display: grid; gap: 6px; padding: 6px; height: 100%; }\n"
            + ".tile { position: relative; background: #000; overflow: hidden; min-height: 0; }\n"
            + ".tile video, .tile img { width: 100%; height: 100%; object-fit: contain; display: block; background: #000; }\n"
            + ".label { position: absolute; top: 8px; left: 10px; color: #fff; background: rgba(0,0,0,.55); font: 700 20px system-ui, sans-serif; padding: 4px 10px; border-radius: 8px; }\n"
            + ".err { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; color: #ff8080; font: 700 22px system-ui, sans-serif; text-align: center; padding: 20px; }\n"
            + "#msg { color: #fff; font: 400 20px system-ui, sans-serif; padding: 24px; }\n"
            + "</style></head><body>\n"
            + "<div id='grid'></div><div id='msg'></div>\n"
            + "<script>\n"
            + "var grid = document.getElementById('grid');\n"
            + "var msg = document.getElementById('msg');\n"
            + "function showMsg(t) { msg.textContent = t; }\n"
            + "function makeTile(labelText, isImg) {\n"
            + "  var d = document.createElement('div'); d.className = 'tile';\n"
            + "  var media = document.createElement(isImg ? 'img' : 'video');\n"
            + "  if (!isImg) { media.muted = true; media.playsInline = true; media.autoplay = true; }\n"
            + "  var l = document.createElement('div'); l.className = 'label'; l.textContent = labelText;\n"
            + "  var e = document.createElement('div'); e.className = 'err'; e.style.display = 'none';\n"
            + "  d.appendChild(media); d.appendChild(l); d.appendChild(e); grid.appendChild(d);\n"
            + "  return { tile: d, media: media, err: e };\n"
            + "}\n"
            + "function playWebrtc(t, src) {\n"
            + "  var video = t.media;\n"
            + "  var pc = new RTCPeerConnection({ iceServers: [] });\n"
            + "  pc.ontrack = function(ev) { video.srcObject = ev.streams[0]; video.play().catch(function(){}); t.err.style.display = 'none'; };\n"
            + "  pc.addTransceiver('video', { direction: 'recvonly' });\n"
            + "  pc.createOffer().then(function(o) { return pc.setLocalDescription(o); })\n"
            + "  .then(function() {\n"
            + "    return new Promise(function(res) {\n"
            + "      if (pc.iceGatheringState === 'complete') return res();\n"
            + "      var h = function() { if (pc.iceGatheringState === 'complete') { pc.removeEventListener('icegatheringstatechange', h); res(); } };\n"
            + "      pc.addEventListener('icegatheringstatechange', h);\n"
            + "      setTimeout(res, 3000);\n"
            + "    });\n"
            + "  })\n"
            + "  .then(function() {\n"
            + "    return fetch('/cam/webrtc?src=' + encodeURIComponent(src), { method: 'POST', headers: { 'Content-Type': 'application/sdp' }, body: pc.localDescription.sdp });\n"
            + "  })\n"
            + "  .then(function(r) { if (!r.ok) throw new Error('signaling HTTP ' + r.status); return r.text(); })\n"
            + "  .then(function(sdp) { return pc.setRemoteDescription({ type: 'answer', sdp: sdp }); })\n"
            + "  .catch(function(e) { t.err.textContent = 'FAIL ' + src + ': ' + e.message; t.err.style.display = 'flex'; });\n"
            + "}\n"
            + "function startSnapshot(t, cam, frigate, idx) {\n"
            + "  var img = t.media;\n"
            + "  function poll() { img.src = frigate + '/api/' + cam + '/latest.jpg?ts=' + Date.now(); }\n"
            + "  img.onerror = function() { t.err.textContent = 'snapshot failed: ' + cam; t.err.style.display = 'flex'; };\n"
            + "  img.onload = function() { t.err.style.display = 'none'; };\n"
            + "  setTimeout(poll, idx * 300);\n"
            + "  setInterval(poll, 1000);\n"
            + "}\n"
            + "fetch('/api/settings').then(function(r) { return r.json(); }).then(function(cfg) {\n"
            + "  var frigate = (cfg.frigate_url || '').replace(/\\/+$/, '');\n"
            + "  var mode = cfg.cam_mode || 'off';\n"
            + "  var cams = (cfg.cameras || '').split(',').map(function(s) { return s.trim(); }).filter(function(s) { return s.length > 0; });\n"
            + "  if (!frigate) { showMsg('Set the Frigate URL in HA Kiosk settings, then reload.'); return; }\n"
            + "  if (mode === 'birdseye') {\n"
            + "    grid.style.gridTemplateColumns = 'repeat(1,1fr)';\n"
            + "    playWebrtc(makeTile('birdseye', false), 'birdseye');\n"
            + "  } else if (mode === 'snapshot') {\n"
            + "    if (!cams.length) { showMsg('No cameras configured.'); return; }\n"
            + "    grid.style.gridTemplateColumns = 'repeat(' + Math.min(cams.length, 3) + ',1fr)';\n"
            + "    cams.forEach(function(c, i) { startSnapshot(makeTile(c, true), c.replace(/_sub$/, ''), frigate, i); });\n"
            + "  } else if (mode === 'webrtc') {\n"
            + "    if (!cams.length) { showMsg('No cameras configured.'); return; }\n"
            + "    fetch('/cam/streams').then(function(r) { return r.json(); }).catch(function() { return {}; }).then(function(streams) {\n"
            + "      var names = cams.map(function(c) {\n"
            + "        if (streams[c + '_sub'] !== undefined) return c + '_sub';\n"
            + "        if (streams[c] !== undefined) return c;\n"
            + "        return c + '_sub';\n"
            + "      });\n"
            + "      grid.style.gridTemplateColumns = 'repeat(' + Math.min(names.length, 3) + ',1fr)';\n"
            + "      names.forEach(function(n) { playWebrtc(makeTile(n, false), n); });\n"
            + "    });\n"
            + "  } else {\n"
            + "    showMsg('Camera mode is off.');\n"
            + "  }\n"
            + "}).catch(function(e) { showMsg('Failed to load settings: ' + e.message); });\n"
            + "</script></body></html>";

    // Web-based configuration page at /setup (phone-friendly): loads and
    // saves every setting through the REST API from the browser. The QR
    // image at the top encodes this page's LAN URL (served by qrBmp()).
    private static final String SETUP_HTML =
            "<!DOCTYPE html>\n"
            + "<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>\n"
            + "<title>HA Kiosk setup</title>\n"
            + "<style>\n"
            + "* { box-sizing: border-box; }\n"
            + "body { margin: 0; font-family: system-ui, sans-serif; background: #181818; color: #eee; padding: 16px; }\n"
            + "h1 { font-size: 24px; margin: 4px 0 8px; }\n"
            + "h2 { font-size: 18px; margin: 22px 0 6px; color: #9fd8ff; }\n"
            + ".qrwrap { text-align: center; margin: 8px 0 4px; }\n"
            + ".qrwrap img { width: 220px; height: 220px; background: #fff; border-radius: 8px; }\n"
            + "#setupUrl { font-size: 15px; color: #bbb; word-break: break-all; }\n"
            + "label { display: block; font-size: 15px; margin: 12px 0 4px; color: #ccc; }\n"
            + "input[type=text], input[type=password], input[type=number], select { width: 100%; font-size: 18px; padding: 12px; border-radius: 8px; border: 1px solid #444; background: #222; color: #fff; }\n"
            + "input[type=range] { width: 100%; height: 36px; }\n"
            + ".chk { display: flex; align-items: center; gap: 12px; font-size: 17px; margin: 14px 0; color: #eee; }\n"
            + ".chk input { width: 26px; height: 26px; }\n"
            + "textarea { width: 100%; font-size: 13px; font-family: ui-monospace, monospace; padding: 10px; border-radius: 8px; border: 1px solid #444; background: #222; color: #fff; }\n"
            + "details { margin: 12px 0; }\n"
            + "summary { font-size: 17px; cursor: pointer; padding: 10px 0; color: #ccc; }\n"
            + "button { font-size: 18px; padding: 14px 18px; border-radius: 10px; border: 0; background: #2f7fd0; color: #fff; margin: 10px 8px 10px 0; }\n"
            + "button.secondary { background: #444; }\n"
            + "#msg { font-size: 16px; margin: 14px 0; min-height: 22px; }\n"
            + "#statusInfo { font-size: 14px; color: #aaa; background: #222; border-radius: 8px; padding: 10px 12px; margin-top: 14px; word-break: break-all; }\n"
            + ".hint { font-size: 13px; color: #888; margin-top: 2px; }\n"
            + "</style></head><body>\n"
            + "<h1>HA Kiosk setup</h1>\n"
            + "<div class='qrwrap'><img id='qrImg' src='/setup/qr.bmp' alt='QR code for this page'><div id='setupUrl'></div></div>\n"
            + "<div id='msg'></div>\n"
            + "<h2>Dashboard</h2>\n"
            + "<label for='url'>Dashboard URL</label><input type='text' id='url' placeholder='http://homeassistant.local:8123/lovelace/dashboard'>\n"
            + "<label for='bg_mode'>Background mode</label><select id='bg_mode'><option value='auto'>Auto (match dashboard)</option><option value='manual'>Manual colour</option></select>\n"
            + "<label for='bg_hex'>Manual background colour (hex)</label><input type='text' id='bg_hex' placeholder='#282A28'>\n"
            + "<div class='chk'><input type='checkbox' id='keep_screen_on'><span>Keep screen on</span></div>\n"
            + "<div class='chk'><input type='checkbox' id='hide_menus'><span>Hide Home Assistant menus</span></div>\n"
            + "<div class='chk'><input type='checkbox' id='center_content'><span>Fit, centre and scale text</span></div>\n"
            + "<label for='text_scale'>Text size percent (100 = default, 140 recommended)</label><input type='number' id='text_scale' min='50' max='300'>\n"
            + "<label for='reload_minutes'>Auto reload every N minutes (0 = off)</label><input type='number' id='reload_minutes' min='0'>\n"
            + "<h2>Auto-dim</h2>\n"
            + "<div class='chk'><input type='checkbox' id='dim_enabled'><span>Dim at night</span></div>\n"
            + "<label for='dim_start'>Dim from (HH:mm)</label><input type='text' id='dim_start' placeholder='22:00'>\n"
            + "<label for='dim_end'>Dim until (HH:mm)</label><input type='text' id='dim_end' placeholder='07:00'>\n"
            + "<label>Dim brightness percent: <span id='dimPctOut'>20%</span></label><input type='range' id='dim_pct_range' min='0' max='99' value='20'><input type='number' id='dim_pct' min='0' max='99'>\n"
            + "<label for='awake_seconds'>Stay awake after touch (seconds)</label><input type='number' id='awake_seconds' min='1' max='3600'>\n"
            + "<h2>Cameras</h2>\n"
            + "<label for='cam_mode'>Camera mode</label><select id='cam_mode'><option value='off'>Off (show dashboard)</option><option value='webrtc'>WebRTC streams</option><option value='snapshot'>Snapshot polling 1 fps</option><option value='birdseye'>Frigate Birdseye</option><option value='native'>Native RTSP viewer</option></select>\n"
            + "<label for='frigate_url'>Frigate URL</label><input type='text' id='frigate_url' placeholder='http://frigate.local:5000'>\n"
            + "<label for='cameras'>Cameras (comma separated)</label><input type='text' id='cameras' placeholder='front_door,driveway,backyard'>\n"
            + "<h2>Advanced</h2>\n"
            + "<label for='cache_mode'>WebView cache mode</label><select id='cache_mode'><option value='default'>Default (normal caching)</option><option value='no-cache'>No cache (always network)</option><option value='cache-else-network'>Cache else network</option></select>\n"
            + "<div class='chk'><input type='checkbox' id='api_enabled'><span>LAN API/MCP server (port 8765, incl. this page)</span></div>\n"
            + "<div class='hint'>Turning this off closes the API/MCP port after saving - re-enable in the device's native settings (long-press dashboard).</div>\n"
            + "<div class='chk'><input type='checkbox' id='allow_media'><span>Allow camera/microphone in web pages</span></div>\n"
            + "<div class='chk'><input type='checkbox' id='debug_webview'><span>WebView remote debugging (diagnostics)</span></div>\n"
            + "<details id='customJsDetails'><summary>Kiosk JavaScript (built-in shown; edit if required, clear to reset)</summary>\n"
            + "<textarea id='custom_js' rows='10'></textarea>\n"
            + "<div class='hint'>Runs instead of the built-in hide/fit/background script when changed. Variables HIDE, CENTER and TEXT_SCALE are predefined. Clearing restores the built-in.</div></details>\n"
            + "<label for='api_token'>API token (only if set on device)</label><input type='password' id='api_token' placeholder='leave blank if none'>\n"
            + "<div class='hint'>If a token is set on the device, enter it here first so this page can load and save settings. It is kept only in this browser tab.</div>\n"
            + "<button id='saveBtn'>Save settings</button><button id='reloadBtn' class='secondary'>Reload dashboard</button><a id='openDash' href='#' style='display:none'><button class='secondary'>Open dashboard</button></a>\n"
            + "<div id='statusInfo'>Loading...</div>\n"
            + "<script>\n"
            + "var firstRun=false;\n"
            + "function $(id){return document.getElementById(id);}\n"
            + "function headers(extra){var h={};var t=$('api_token').value.trim();if(t)h['Authorization']='Bearer '+t;if(extra)h['Content-Type']='application/json';return h;}\n"
            + "function setMsg(t){$('msg').textContent=t;}\n"
            + "function fill(cfg){\n"
            + "  var ids=['url','bg_mode','bg_hex','reload_minutes','text_scale','dim_start','dim_end','awake_seconds','cam_mode','frigate_url','cameras','cache_mode','custom_js'];\n"
            + "  for(var i=0;i<ids.length;i++){var el=$(ids[i]);if(el&&cfg[ids[i]]!==undefined)el.value=cfg[ids[i]];}\n"
            + "  var cbs=['keep_screen_on','hide_menus','center_content','allow_media','debug_webview','dim_enabled','api_enabled'];\n"
            + "  for(var j=0;j<cbs.length;j++){var c=$(cbs[j]);if(c)c.checked=!!cfg[cbs[j]];}\n"
            + "  var pct=(cfg.dim_pct!==undefined?cfg.dim_pct:20);$('dim_pct').value=pct;$('dim_pct_range').value=pct;$('dimPctOut').textContent=pct+'%';\n"
            + "  if(cfg.url){var a=$('openDash');a.href=cfg.url;a.style.display='inline';}\n"
            + "  if(cfg.custom_js&&cfg.custom_js.length<10000){var det=$('customJsDetails');if(det)det.open=true;}\n"
            + "}\n"
            + "function gather(){\n"
            + "  var o={};\n"
            + "  var ids=['url','bg_mode','bg_hex','dim_start','dim_end','cam_mode','frigate_url','cameras','cache_mode','custom_js'];\n"
            + "  for(var i=0;i<ids.length;i++)o[ids[i]]=$(ids[i]).value.trim();\n"
            + "  var cbs=['keep_screen_on','hide_menus','center_content','allow_media','debug_webview','dim_enabled','api_enabled'];\n"
            + "  for(var j=0;j<cbs.length;j++)o[cbs[j]]=$(cbs[j]).checked;\n"
            + "  var nums=['reload_minutes','text_scale','dim_pct','awake_seconds'];\n"
            + "  for(var k=0;k<nums.length;k++){var v=parseInt($(nums[k]).value,10);if(!isNaN(v))o[nums[k]]=v;}\n"
            + "  o['api_token']=$('api_token').value.trim();\n"
            + "  return o;\n"
            + "}\n"
            + "function loadAll(){\n"
            + "  fetch('/api/settings',{headers:headers(false)}).then(function(r){if(!r.ok)throw new Error('settings HTTP '+r.status);return r.json();}).then(function(cfg){\n"
            + "    firstRun=!cfg.url;\n"
            + "    fill(cfg);\n"
            + "    return fetch('/api/status',{headers:headers(false)});\n"
            + "  }).then(function(r){return r.json();}).then(function(st){\n"
            + "    $('setupUrl').textContent=st.setup_url||'';\n"
            + "    $('statusInfo').textContent='Version '+st.version+' | Loaded: '+(st.loaded_url||'-')+' | Saved: '+(st.saved_url||'-')+' | Dimmed: '+(st.dimmed_now?'yes':'no');\n"
            + "  }).catch(function(e){setMsg('Could not load settings: '+e.message+' (enter the API token if one is set, then reopen this page)');});\n"
            + "}\n"
            + "$('dim_pct_range').addEventListener('input',function(){var v=this.value;$('dim_pct').value=v;$('dimPctOut').textContent=v+'%';});\n"
            + "$('dim_pct').addEventListener('input',function(){var v=this.value;$('dim_pct_range').value=v;$('dimPctOut').textContent=v+'%';});\n"
            + "$('saveBtn').addEventListener('click',function(){\n"
            + "  var payload=gather();\n"
            + "  fetch('/api/settings',{method:'POST',headers:headers(true),body:JSON.stringify(payload)}).then(function(r){\n"
            + "    if(!r.ok)throw new Error('save HTTP '+r.status);\n"
            + "    return r.json();\n"
            + "  }).then(function(cfg){\n"
            + "    setMsg('Saved.');\n"
            + "    fill(cfg);\n"
            + "    if(firstRun&&cfg.url){setMsg('Saved. Opening dashboard...');setTimeout(function(){window.location.href=cfg.url;},600);}\n"
            + "  }).catch(function(e){setMsg('Save failed: '+e.message);});\n"
            + "});\n"
            + "$('reloadBtn').addEventListener('click',function(){\n"
            + "  fetch('/api/reload',{method:'POST',headers:headers(false)}).then(function(){setMsg('Dashboard reloading...');}).catch(function(e){setMsg('Reload failed: '+e.message);});\n"
            + "});\n"
            + "loadAll();\n"
            + "</script></body></html>";

    private void handleMcp(Socket socket, String body) throws Exception {
        JSONObject req = new JSONObject(body);
        String method = req.optString("method", "");
        Object id = req.has("id") ? req.opt("id") : null;
        boolean isNotification = id == null || id == JSONObject.NULL;
        JSONObject response = new JSONObject();
        response.put("jsonrpc", "2.0");
        if (!isNotification) response.put("id", id);
        if ("initialize".equals(method)) {
            JSONObject result = new JSONObject();
            result.put("protocolVersion", "2024-11-05");
            JSONObject caps = new JSONObject();
            caps.put("tools", new JSONObject());
            result.put("capabilities", caps);
            JSONObject info = new JSONObject();
            info.put("name", "ha-kiosk");
            info.put("version", "2.44");
            result.put("serverInfo", info);
            response.put("result", result);
            respond(socket, 200, response.toString());
        } else if ("notifications/initialized".equals(method) || "notifications/cancelled".equals(method)) {
            respond(socket, 202, "");
        } else if ("ping".equals(method)) {
            response.put("result", new JSONObject());
            respond(socket, 200, response.toString());
        } else if ("tools/list".equals(method)) {
            JSONObject result = new JSONObject();
            result.put("tools", toolDefinitions());
            response.put("result", result);
            respond(socket, 200, response.toString());
        } else if ("tools/call".equals(method)) {
            JSONObject params = req.optJSONObject("params");
            String name = params != null ? params.optString("name", "") : "";
            JSONObject args = params != null ? params.optJSONObject("arguments") : null;
            if (args == null) args = new JSONObject();
            JSONObject result = callTool(name, args);
            response.put("result", result);
            respond(socket, 200, response.toString());
        } else {
            response.put("error", rpcError(-32601, "method not found: " + method));
            respond(socket, 200, response.toString());
        }
    }

    private JSONObject callTool(String name, JSONObject args) {
        try {
            if ("ha_kiosk_get_settings".equals(name)) {
                return textResult(callback.getSettings().toString(), false);
            } else if ("ha_kiosk_set_settings".equals(name)) {
                JSONObject patch = args.optJSONObject("settings");
                if (patch == null) patch = args;
                boolean ok = callback.updateSettings(patch);
                if (ok) {
                    return textResult(callback.getSettings().toString(), false);
                }
                return textResult("invalid settings", true);
            } else if ("ha_kiosk_set_url".equals(name)) {
                JSONObject patch = new JSONObject();
                patch.put("url", args.optString("url", ""));
                boolean ok = callback.updateSettings(patch);
                return textResult(ok ? callback.getSettings().toString() : "invalid url", !ok);
            } else if ("ha_kiosk_reload".equals(name)) {
                callback.reloadPage();
                return textResult("{\"ok\":true}", false);
            } else if ("ha_kiosk_get_status".equals(name)) {
                return textResult(callback.getStatus().toString(), false);
            }
            return textResult("unknown tool: " + name, true);
        } catch (Exception e) {
            return textResult("error: " + e.getMessage(), true);
        }
    }

    private static JSONObject textResult(String text, boolean isError) {
        JSONObject result = new JSONObject();
        JSONArray content = new JSONArray();
        JSONObject item = new JSONObject();
        try {
            item.put("type", "text");
            item.put("text", text);
            content.put(item);
            result.put("content", content);
            result.put("isError", isError);
        } catch (JSONException ignored) {
        }
        return result;
    }

    private static JSONObject rpcError(int code, String message) {
        JSONObject err = new JSONObject();
        try {
            err.put("code", code);
            err.put("message", message);
        } catch (JSONException ignored) {
        }
        return err;
    }

    private static String jsonError(String message) {
        return "{\"error\":\"" + message.replace("\"", "'") + "\"}";
    }

    private static JSONObject settingsSchema() {
        JSONObject props = new JSONObject();
        try {
            props.put("url", schema("string", "Home Assistant dashboard URL"));
            props.put("bg_mode", schema("string", "auto or manual background"));
            props.put("bg_hex", schema("string", "Manual background hex colour, e.g. #282A28"));
            props.put("keep_screen_on", schema("boolean", "Keep screen on while dashboard is shown"));
            props.put("hide_menus", schema("boolean", "Hide Home Assistant sidebar and header"));
            props.put("center_content", schema("boolean", "Fit dashboard to screen and centre vertically"));
            props.put("allow_media", schema("boolean", "Allow camera/microphone requests from the page"));
            props.put("debug_webview", schema("boolean", "Enable WebView remote debugging (diagnostics)"));
            props.put("reload_minutes", schema("integer", "Periodic reload interval in minutes (0 = off)"));
            props.put("text_scale", schema("integer", "Text size percent, 50-300 (100 = HA default, 140 recommended)"));
            props.put("dim_enabled", schema("boolean", "Enable scheduled auto-dim"));
            props.put("dim_start", schema("string", "Dim start time HH:mm device clock"));
            props.put("dim_end", schema("string", "Dim end time HH:mm device clock"));
            props.put("dim_pct", schema("integer", "Dim brightness percent 0-99"));
            props.put("awake_seconds", schema("integer", "Seconds to stay undimmed after a touch, 1-3600"));
            props.put("api_token", schema("string", "LAN API/MCP bearer token (blank = open on home network)"));
            props.put("cam_mode", schema("string", "Built-in camera display mode: off, webrtc, snapshot, birdseye or native (native RTSP/MediaPlayer viewer, no WebView)"));
            props.put("frigate_url", schema("string", "Frigate base URL for camera modes, e.g. http://frigate.local:5000"));
            props.put("cameras", schema("string", "Comma-separated camera names for webrtc/snapshot modes, e.g. front_door,driveway,backyard"));
            props.put("cache_mode", schema("string", "WebView cache mode: default, no-cache (never use cache, always network) or cache-else-network"));
            props.put("api_enabled", schema("boolean", "LAN API/MCP server on port 8765 (also serves the web setup page and web camera modes). Turn off to close the port entirely; re-enable in native settings"));
            props.put("custom_js", schema("string", "Kiosk JavaScript injected into the HA frontend (hide menus, fit/centre, background matching). Empty means the built-in script; setting it replaces the built-in entirely - it runs with HIDE, CENTER and TEXT_SCALE variables predefined. Max 32768 chars"));
        } catch (JSONException ignored) {
        }
        return props;
    }

    private static JSONObject schema(String type, String description) {
        JSONObject s = new JSONObject();
        try {
            s.put("type", type);
            s.put("description", description);
        } catch (JSONException ignored) {
        }
        return s;
    }

    private static JSONArray toolDefinitions() {
        JSONArray tools = new JSONArray();
        try {
            tools.put(tool("ha_kiosk_get_settings",
                    "Get all current HA Kiosk settings as JSON",
                    new JSONObject().put("type", "object")));
            JSONObject setSchema = new JSONObject();
            setSchema.put("type", "object");
            JSONObject setProps = new JSONObject();
            setProps.put("settings", settingsSchema());
            setSchema.put("properties", setProps);
            tools.put(tool("ha_kiosk_set_settings",
                    "Update any HA Kiosk settings (partial object; omitted keys unchanged)",
                    setSchema));
            JSONObject urlSchema = new JSONObject();
            urlSchema.put("type", "object");
            JSONObject urlProps = new JSONObject();
            urlProps.put("url", schema("string", "Dashboard URL to load"));
            urlSchema.put("properties", urlProps);
            JSONArray required = new JSONArray();
            required.put("url");
            urlSchema.put("required", required);
            tools.put(tool("ha_kiosk_set_url",
                    "Set the dashboard URL and reload", urlSchema));
            tools.put(tool("ha_kiosk_reload",
                    "Reload the currently displayed page",
                    new JSONObject().put("type", "object")));
            tools.put(tool("ha_kiosk_get_status",
                    "Get app status (loaded URL, version, brightness/dim state, API port)",
                    new JSONObject().put("type", "object")));
        } catch (JSONException ignored) {
        }
        return tools;
    }

    private static JSONObject tool(String name, String description, JSONObject inputSchema) {
        JSONObject t = new JSONObject();
        try {
            t.put("name", name);
            t.put("description", description);
            t.put("inputSchema", inputSchema);
        } catch (JSONException ignored) {
        }
        return t;
    }

    static String lanIpAddress() {
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs != null && ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "127.0.0.1";
    }

    static String setupUrl() {
        return "http://" + lanIpAddress() + ":" + PORT + "/setup";
    }

    private static void putLe32(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
        b[off + 2] = (byte) (v >> 16);
        b[off + 3] = (byte) (v >> 24);
    }

    private static void putLe16(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
    }

    private byte[] qrBmp() throws Exception {
        QrCode qr = QrCode.encodeText(setupUrl(), QrCode.Ecc.MEDIUM);
        int modules = qr.size;
        int scale = 6;
        int border = 4;
        int dim = (modules + border * 2) * scale;
        int rowSize = ((dim * 3 + 3) / 4) * 4;
        int imgSize = rowSize * dim;
        byte[] out = new byte[54 + imgSize];
        out[0] = 'B';
        out[1] = 'M';
        putLe32(out, 2, out.length);
        putLe32(out, 10, 54);
        putLe32(out, 14, 40);
        putLe32(out, 18, dim);
        putLe32(out, 22, -dim);
        putLe16(out, 26, 1);
        putLe16(out, 28, 24);
        putLe32(out, 34, imgSize);
        for (int y = 0; y < dim; y++) {
            int my = y / scale - border;
            for (int x = 0; x < dim; x++) {
                int mx = x / scale - border;
                boolean dark = mx >= 0 && mx < modules && my >= 0 && my < modules
                        && qr.getModule(mx, my);
                int idx = 54 + y * rowSize + x * 3;
                byte v = dark ? (byte) 0 : (byte) 255;
                out[idx] = v;
                out[idx + 1] = v;
                out[idx + 2] = v;
            }
        }
        return out;
    }

    private void respondBytes(Socket socket, int status, byte[] bodyBytes, String contentType) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        String head = "HTTP/1.1 " + status + " " + reason(status) + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Connection: close\r\n\r\n";
        buffer.write(head.getBytes(StandardCharsets.US_ASCII));
        buffer.write(bodyBytes);
        OutputStream out = socket.getOutputStream();
        out.write(buffer.toByteArray());
        out.flush();
    }

    private String frigateBase() {
        String f = callback.getSettings().optString("frigate_url", "").trim();
        while (f.endsWith("/")) f = f.substring(0, f.length() - 1);
        return f;
    }

    private void proxyFrigate(Socket socket, String frigatePath, String method, String body, String contentType) throws Exception {
        String base = frigateBase();
        if (base.isEmpty()) {
            respond(socket, 400, jsonError("frigate_url not set"));
            return;
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(base + frigatePath).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod(method);
        if ("POST".equals(method)) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/sdp");
            byte[] payload = (body == null ? "" : body).getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(payload.length);
            OutputStream out = conn.getOutputStream();
            out.write(payload);
            out.close();
        }
        int code = conn.getResponseCode();
        InputStream stream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String text = readAll(stream);
        conn.disconnect();
        respondWithType(socket, code, text, contentType);
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) return "";
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = stream.read(chunk)) >= 0) buf.write(chunk, 0, n);
        stream.close();
        return new String(buf.toByteArray(), StandardCharsets.UTF_8);
    }

    private void respond(Socket socket, int status, String body) throws Exception {
        respondWithType(socket, status, body, "application/json");
    }

    private void respondWithType(Socket socket, int status, String body, String contentType) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + status + " " + reason(status) + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Connection: close\r\n\r\n";
        buffer.write(head.getBytes(StandardCharsets.US_ASCII));
        buffer.write(bodyBytes);
        OutputStream out = socket.getOutputStream();
        out.write(buffer.toByteArray());
        out.flush();
    }

    private static String reason(int status) {
        switch (status) {
            case 200: return "OK";
            case 202: return "Accepted";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 404: return "Not Found";
            default: return "Error";
        }
    }
}
