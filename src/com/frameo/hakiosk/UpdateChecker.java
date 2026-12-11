package com.frameo.hakiosk;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Checks GitHub Releases for a newer HA Kiosk build and downloads it via
 * DownloadManager. The activity owns the dialog and the download-complete
 * receiver; this helper only does the network check and the install intent.
 */
public class UpdateChecker {
    private static final String TAG = "HaKioskUpdate";
    private static final String LATEST_URL =
            "https://api.github.com/repos/mrc04d/ha-kiosk/releases/latest";
    public static final String UPDATE_FILENAME = "HaKiosk-update.apk";

    public interface Listener {
        // Called on the UI thread. tag is null when no newer release was
        // found (or the check failed); otherwise tag/name/body/apkUrl are set.
        void onResult(String tag, String name, String body, String apkUrl);
    }

    public static void checkAsync(final Activity activity, final boolean force,
                                  final Listener listener) {
        new Thread(new Runnable() {
            @Override public void run() {
                String tag = null, name = null, body = null, apkUrl = null;
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(LATEST_URL).openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    conn.setRequestProperty("User-Agent", "HA-Kiosk-Updater");
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    int code = conn.getResponseCode();
                    if (code == 200) {
                        BufferedReader reader = new BufferedReader(
                                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                        reader.close();
                        JSONObject root = new JSONObject(sb.toString());
                        String rawTag = root.optString("tag_name", "");
                        String latest = rawTag.startsWith("v") ? rawTag.substring(1) : rawTag;
                        String current = activity.getPackageManager()
                                .getPackageInfo(activity.getPackageName(), 0).versionName;
                        if (!latest.isEmpty() && (force || compareVersions(latest, current) > 0)) {
                            tag = rawTag;
                            name = root.optString("name", rawTag);
                            body = root.optString("body", "");
                            JSONArray assets = root.optJSONArray("assets");
                            if (assets != null) {
                                for (int i = 0; i < assets.length(); i++) {
                                    JSONObject a = assets.getJSONObject(i);
                                    String an = a.optString("name", "");
                                    if (an.endsWith(".apk")) {
                                        apkUrl = a.optString("browser_download_url", "");
                                        break;
                                    }
                                }
                            }
                            if (apkUrl == null || apkUrl.isEmpty()) tag = null;
                        }
                        Log.d(TAG, "latest=" + rawTag + " current=" + current
                                + " update=" + (tag != null));
                    } else {
                        Log.d(TAG, "check HTTP " + code);
                    }
                    conn.disconnect();
                } catch (Exception e) {
                    Log.d(TAG, "check failed: " + e.getMessage());
                }
                final String fTag = tag, fName = name, fBody = body, fUrl = apkUrl;
                activity.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        listener.onResult(fTag, fName, fBody, fUrl);
                    }
                });
            }
        }).start();
    }

    static int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int va = i < pa.length ? parseNum(pa[i]) : 0;
            int vb = i < pb.length ? parseNum(pb[i]) : 0;
            if (va != vb) return va > vb ? 1 : -1;
        }
        return 0;
    }

    private static int parseNum(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    public static long downloadUpdate(Context context, String apkUrl) {
        DownloadManager dm = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir != null) dir.mkdirs();
        File existing = dir != null ? new File(dir, UPDATE_FILENAME) : null;
        if (existing != null && existing.exists()) existing.delete();
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(apkUrl));
        req.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, UPDATE_FILENAME);
        // VISIBILITY_HIDDEN crashes enqueue on this ROM's DownloadProvider
        // (SecurityException: Invalid value for visibility: 2); notify instead.
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setTitle("HA Kiosk update");
        req.setMimeType("application/vnd.android.package-archive");
        return dm.enqueue(req);
    }

    public static File downloadedFile(Context context) {
        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return dir != null ? new File(dir, UPDATE_FILENAME) : null;
    }

    public static final String ACTION_INSTALL_RESULT = "com.frameo.hakiosk.INSTALL_RESULT";

    // Install via a PackageInstaller session instead of an ACTION_VIEW
    // intent: this ROM's installer activity only resolves file:// VIEW
    // intents ("No Activity found" for content://), while sessions work
    // regardless of URI scheme and still show the system confirmation UI.
    public static void installApk(Context context, File file) {
        try {
            android.content.pm.PackageInstaller pm = context.getPackageManager().getPackageInstaller();
            android.content.pm.PackageInstaller.SessionParams params =
                    new android.content.pm.PackageInstaller.SessionParams(
                            android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(context.getPackageName());
            int sessionId = pm.createSession(params);
            android.content.pm.PackageInstaller.Session session = pm.openSession(sessionId);
            java.io.InputStream in = new java.io.FileInputStream(file);
            java.io.OutputStream out = session.openWrite("update.apk", 0, -1);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            session.fsync(out);
            out.close();
            in.close();
            Intent resultIntent = new Intent(ACTION_INSTALL_RESULT);
            resultIntent.setPackage(context.getPackageName());
            android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(
                    context, 0, resultIntent, android.app.PendingIntent.FLAG_UPDATE_CURRENT);
            Log.d(TAG, "committing install session " + sessionId);
            session.commit(pi.getIntentSender());
            session.close();
        } catch (Exception e) {
            Log.d(TAG, "session install failed: " + e.getMessage());
        }
    }
}
