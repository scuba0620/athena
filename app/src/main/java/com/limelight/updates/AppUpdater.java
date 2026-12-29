package com.limelight.updates;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Updates the app from the releases of its GitHub repository.
 *
 * The user confirms the download here and the installation in Android's own prompt. Android only
 * installs an update that is signed with the same key as the installed app.
 */
public final class AppUpdater {
    private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/scuba0620/athena/releases/latest";
    private static final String DOWNLOAD_PREFIX =
            "https://github.com/scuba0620/athena/releases/download/";
    private static final String APK_NAME = "Athena.apk";
    private static final String TAG_PREFIX = "athena-";

    private static final String PREFS = "app_updater";
    private static final String PREF_LAST_CHECK = "last_check";
    private static final String PREF_LAST_OFFERED = "last_offered_build";
    private static final long AUTO_CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L;
    private static final int TIMEOUT_MS = 15000;

    private static final AtomicBoolean busy = new AtomicBoolean();

    private static class Release {
        int build;
        String notes;
        String url;
        long size;
        String sha256;
    }

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private AppUpdater(Context context) {
        this.context = context;
    }

    /** Quietly looks for an update now and then, and offers each build only once. */
    public static void checkAutomatically(Activity activity) {
        // Local builds have no build number to compare
        if (BuildConfig.ATHENA_BUILD == 0) {
            return;
        }

        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long elapsed = System.currentTimeMillis() - prefs.getLong(PREF_LAST_CHECK, 0);
        if (elapsed < 0 || elapsed >= AUTO_CHECK_INTERVAL_MS) {
            new AppUpdater(activity).check(false);
        }
    }

    public static void checkNow(Context context) {
        new AppUpdater(context).check(true);
    }

    /** @return the build number in a release tag such as "athena-12", or -1 if it has none */
    static int parseBuild(String tag) {
        if (tag == null || !tag.startsWith(TAG_PREFIX)) {
            return -1;
        }
        try {
            return Integer.parseInt(tag.substring(TAG_PREFIX.length()));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void check(boolean manual) {
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        if (manual) {
            toast(R.string.update_checking);
        }

        new Thread(() -> {
            Release release = null;
            boolean failed = false;
            try {
                release = fetchLatestRelease();
            } catch (IOException | JSONException e) {
                LimeLog.warning("Update check failed: " + e);
                failed = true;
            }

            Release result = release;
            boolean checkFailed = failed;
            handler.post(() -> {
                busy.set(false);
                onChecked(result, checkFailed, manual);
            });
        }, "Update check").start();
    }

    private void onChecked(Release release, boolean failed, boolean manual) {
        if (failed) {
            if (manual) {
                toast(R.string.update_check_failed);
            }
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putLong(PREF_LAST_CHECK, System.currentTimeMillis()).apply();

        if (release == null || release.build <= BuildConfig.ATHENA_BUILD) {
            if (manual) {
                toast(R.string.update_none);
            }
            return;
        }

        if ((!manual && prefs.getInt(PREF_LAST_OFFERED, 0) == release.build) || !canShowDialog()) {
            return;
        }
        prefs.edit().putInt(PREF_LAST_OFFERED, release.build).apply();

        new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.update_available_title, release.build))
                .setMessage(context.getString(R.string.update_available_message,
                        BuildConfig.ATHENA_BUILD, release.notes))
                .setPositiveButton(R.string.update_install, (d, w) -> download(release))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private void download(Release release) {
        if (!busy.compareAndSet(false, true)) {
            return;
        }

        AtomicBoolean cancelled = new AtomicBoolean();
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.update_downloading)
                .setMessage("0%")
                .setCancelable(false)
                .setNegativeButton(R.string.update_cancel, (d, w) -> cancelled.set(true))
                .show();

        new Thread(() -> {
            File apk = null;
            try {
                apk = downloadApk(release, cancelled, percent -> handler.post(() ->
                        dialog.setMessage(String.format(Locale.getDefault(), "%d%%", percent))));
            } catch (IOException | NoSuchAlgorithmException e) {
                LimeLog.warning("Update download failed: " + e);
            }

            File result = apk;
            handler.post(() -> {
                busy.set(false);
                if (!canShowDialog()) {
                    return;
                }
                dialog.dismiss();
                if (cancelled.get()) {
                    return;
                }
                if (result == null) {
                    toast(R.string.update_download_failed);
                } else {
                    install(result);
                }
            });
        }, "Update download").start();
    }

    private void install(File apk) {
        Uri uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", apk);
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (RuntimeException e) {
            LimeLog.warning("Unable to open the installer: " + e);
            toast(R.string.update_download_failed);
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("User-Agent", "Athena-Android");
        return connection;
    }

    private static void requireOk(HttpURLConnection connection) throws IOException {
        int code = connection.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            throw new IOException("HTTP " + code);
        }
    }

    /** @return null if the latest release has nothing that this app can install */
    private static Release fetchLatestRelease() throws IOException, JSONException {
        HttpURLConnection connection = open(LATEST_RELEASE_URL);
        String body;
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            requireOk(connection);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
            }
            body = out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }

        JSONObject json = new JSONObject(body);
        JSONArray assets = json.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String url = asset.getString("browser_download_url");
            if (APK_NAME.equals(asset.getString("name")) && url.startsWith(DOWNLOAD_PREFIX)) {
                Release release = new Release();
                release.build = parseBuild(json.getString("tag_name"));
                release.notes = json.isNull("body") ? "" : json.optString("body").trim();
                release.url = url;
                release.size = asset.getLong("size");
                String digest = asset.isNull("digest") ? "" : asset.optString("digest");
                release.sha256 = digest.startsWith("sha256:") ? digest.substring(7) : null;
                return release;
            }
        }
        return null;
    }

    private interface Progress {
        void onProgress(int percent);
    }

    /** @return null if the download was cancelled */
    private File downloadApk(Release release, AtomicBoolean cancelled, Progress progress)
            throws IOException, NoSuchAlgorithmException {
        File dir = new File(context.getCacheDir(), "updates");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Unable to create " + dir);
        }
        File apk = new File(dir, APK_NAME);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long total = 0;
        HttpURLConnection connection = open(release.url);
        try {
            requireOk(connection);
            try (InputStream in = connection.getInputStream();
                 OutputStream out = new FileOutputStream(apk)) {
                byte[] buffer = new byte[65536];
                int read;
                int lastPercent = 0;
                while ((read = in.read(buffer)) != -1) {
                    if (cancelled.get()) {
                        return null;
                    }
                    out.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                    total += read;

                    int percent = (int) (total * 100 / Math.max(release.size, 1));
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        progress.onProgress(Math.min(percent, 100));
                    }
                }
            }
        } finally {
            connection.disconnect();
        }

        if (total != release.size) {
            throw new IOException("Expected " + release.size + " bytes but got " + total);
        }
        if (release.sha256 != null) {
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) {
                hex.append(String.format(Locale.ROOT, "%02x", b));
            }
            if (!release.sha256.equalsIgnoreCase(hex.toString())) {
                throw new IOException("Checksum mismatch");
            }
        }
        return apk;
    }

    private boolean canShowDialog() {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return !((Activity) current).isFinishing() && !((Activity) current).isDestroyed();
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return false;
    }

    private void toast(int message) {
        Toast.makeText(context.getApplicationContext(), message, Toast.LENGTH_SHORT).show();
    }
}
