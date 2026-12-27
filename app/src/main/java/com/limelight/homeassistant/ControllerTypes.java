package com.limelight.homeassistant;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;

import com.limelight.LimeLog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * The controller type for each game, kept in Vibepollo like the LG version does, so the TVs, this app and
 * Home Assistant all share one list. Just before a game starts, its type is written to Vibepollo's own
 * "gamepad" setting, which Vibepollo applies when the stream starts.
 *
 * The address and API token come from the same vibepollo.ini the TVs use. It's copied into this app's
 * external files folder over ADB, then moved into private storage and deleted the next time the app is opened.
 */
public class ControllerTypes {
    public interface Callback {
        /** Called on the main thread */
        void onDone(boolean ok);
    }

    private static final String PREFS_NAME = "Vibepollo";
    private static final String CONFIG_FILE = "vibepollo.ini";
    private static final int TIMEOUT_SECONDS = 4;

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Lower case game name -> type. Games that have never had a type chosen aren't in here.
    private static volatile Map<String, ControllerType> types = new HashMap<>();
    private static volatile boolean loaded;

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static synchronized void importConfig(Context context) {
        File dir = context.getExternalFilesDir(null);
        File file = dir != null ? new File(dir, CONFIG_FILE) : null;
        if (file == null || !file.exists()) {
            return;
        }

        SharedPreferences.Editor editor = prefs(context).edit();
        boolean valid = false;
        boolean hasGameList = false;
        Set<String> games = new HashSet<>();
        Map<String, String> stream = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int equals = line.indexOf('=');
                if (equals < 0 || line.trim().startsWith("#") || line.trim().startsWith(";")) {
                    continue;
                }
                String key = line.substring(0, equals).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(equals + 1).trim();
                if (key.equals("url")) {
                    while (value.endsWith("/")) {
                        value = value.substring(0, value.length() - 1);
                    }
                    if (!value.startsWith("https://")) {
                        LimeLog.warning("Ignoring Vibepollo address that isn't https");
                        continue;
                    }
                    editor.putString("url", value);
                } else if (key.equals("token")) {
                    editor.putString("token", value);
                    valid = !value.isEmpty();
                } else if (key.equals("default")) {
                    editor.putString("default", value);
                } else if (key.equals("report_url")) {
                    StreamReporter.saveReportUrl(context, value);
                } else if (key.equals("game_list")) {
                    hasGameList = value.equals("1");
                } else if (key.equals("game")) {
                    games.add(value);
                } else if (key.equals("resolution") || key.equals("fps") || key.equals("bitrate_kbps")) {
                    stream.put(key, value);
                }
            }
        } catch (IOException e) {
            LimeLog.warning("Couldn't read vibepollo.ini: " + e.getMessage());
            return;
        }

        if (hasGameList) {
            GameFilter.save(context, games);
        }
        applyStreamQuality(context, stream);

        if (valid) {
            editor.apply();
            LimeLog.info("Vibepollo settings imported");
        }
        if (!file.delete()) {
            LimeLog.warning("Couldn't delete vibepollo.ini after reading it");
        }
    }

    /**
     * Only applied when Home Assistant's choice changes, so anything picked in the settings here is kept until then.
     */
    private static void applyStreamQuality(Context context, Map<String, String> stream) {
        String resolution = stream.get("resolution");
        String fps = stream.get("fps");
        String bitrate = stream.get("bitrate_kbps");
        if (resolution == null || fps == null || bitrate == null ||
                !resolution.matches("[0-9]{3,4}x[0-9]{3,4}") || !fps.matches("[0-9]{2,3}") ||
                !bitrate.matches("[0-9]{4,6}")) {
            return;
        }
        String quality = resolution + " " + fps + " " + bitrate;
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        if (quality.equals(settings.getString("ha_stream_quality", null))) {
            return;
        }
        settings.edit()
                .putString("ha_stream_quality", quality)
                .putString("list_resolution", resolution)
                .putString("list_fps", fps)
                .putInt("seekbar_bitrate_kbps", Integer.parseInt(bitrate))
                // Otherwise the settings page drops frame rates above the screen's own
                .putBoolean("checkbox_unlock_fps", Integer.parseInt(fps) > 60)
                .apply();
    }

    static void importConfigInBackground(Context context) {
        final Context appContext = context.getApplicationContext();
        executor.execute(() -> importConfig(appContext));
    }

    public static boolean isConfigured(Context context) {
        importConfig(context);
        SharedPreferences prefs = prefs(context);
        return prefs.contains("url") && prefs.contains("token");
    }

    /** True once the list has been read from Vibepollo */
    public static boolean isLoaded() {
        return loaded;
    }

    private static String key(String appName) {
        return appName == null ? "" : appName.trim().toLowerCase(Locale.ROOT);
    }

    /** False if nobody has ever picked a type for this game */
    public static boolean hasChoice(String appName) {
        return types.containsKey(key(appName));
    }

    public static ControllerType get(String appName) {
        ControllerType type = types.get(key(appName));
        return type != null ? type : ControllerType.DEFAULT;
    }

    /** The type used for games left on Default */
    public static ControllerType getDefault(Context context) {
        ControllerType type = ControllerType.fromValue(prefs(context).getString("default", "xbox"));
        return type != ControllerType.DEFAULT ? type : ControllerType.XBOX;
    }

    /** The type a game will really use */
    public static ControllerType getEffective(Context context, String appName) {
        ControllerType type = get(appName);
        return type != ControllerType.DEFAULT ? type : getDefault(context);
    }

    /** Reads every game's type from Vibepollo */
    public static void refresh(Context context, X509Certificate cert, Callback callback) {
        run(context, cert, callback, Api::readApps);
    }

    /** Sets Vibepollo up for this game. Call it just before starting the stream. */
    public static void apply(Context context, X509Certificate cert, final String appName, Callback callback) {
        final Context appContext = context.getApplicationContext();
        run(context, cert, callback, api -> {
            try {
                api.readApps();
            } catch (IOException | JSONException e) {
                // Use what we last knew
                LimeLog.warning("Couldn't read controller types: " + e.getMessage());
            }
            JSONObject body = new JSONObject();
            body.put("gamepad", getEffective(appContext, appName).vibepolloValue);
            api.call("PATCH", "/api/config", body.toString());
        });
    }

    /** Saves the type for a game in Vibepollo */
    public static void set(Context context, X509Certificate cert, final String appName, final ControllerType type,
                           Callback callback) {
        // Show it straight away
        putType(appName, type);

        run(context, cert, callback, api -> {
            JSONArray apps = api.readApps();
            putType(appName, type);
            for (int i = 0; i < apps.length(); i++) {
                JSONObject app = apps.getJSONObject(i);
                if (key(app.optString("name")).equals(key(appName))) {
                    // Vibepollo identifies the app by its uuid. These two are only for its own lists.
                    app.remove("index");
                    app.remove("id");
                    app.put("gamepad", type.vibepolloValue);
                    api.call("POST", "/api/apps", app.toString());
                    return;
                }
            }
            throw new IOException("Not in Vibepollo's list: " + appName);
        });
    }

    private static synchronized void putType(String appName, ControllerType type) {
        Map<String, ControllerType> updated = new HashMap<>(types);
        updated.put(key(appName), type);
        types = updated;
    }

    private interface Job {
        void run(Api api) throws IOException, JSONException;
    }

    private static void run(Context context, final X509Certificate cert, final Callback callback, final Job job) {
        final Context appContext = context.getApplicationContext();
        executor.execute(() -> {
            boolean ok = false;
            if (cert != null && isConfigured(appContext)) {
                SharedPreferences prefs = prefs(appContext);
                try {
                    job.run(new Api(prefs.getString("url", ""), prefs.getString("token", ""), cert));
                    ok = true;
                } catch (IOException | JSONException | GeneralSecurityException | IllegalArgumentException e) {
                    LimeLog.warning("Vibepollo controller settings failed: " + e.getMessage());
                }
            }
            if (callback != null) {
                final boolean result = ok;
                mainHandler.post(() -> callback.onDone(result));
            }
        });
    }

    private static class Api {
        private final String url;
        private final String token;
        private final OkHttpClient client;
        private String csrfToken;

        @SuppressLint("CustomX509TrustManager")
        Api(String url, String token, final X509Certificate cert) throws GeneralSecurityException {
            this.url = url;
            this.token = token;

            // Vibepollo's web page uses the same self-signed certificate we saw when pairing, so only accept that one
            X509TrustManager trustManager = new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    throw new CertificateException("Not a server");
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    if (chain == null || chain.length == 0 || !chain[0].equals(cert)) {
                        throw new CertificateException("Not the PC we're paired with");
                    }
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            };
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{trustManager}, new SecureRandom());

            client = new OkHttpClient.Builder()
                    .sslSocketFactory(sslContext.getSocketFactory(), trustManager)
                    // The certificate itself is checked above, and it has no address in it to compare
                    .hostnameVerifier((hostname, session) -> true)
                    .followRedirects(false)
                    .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .build();
        }

        String call(String method, String path, String body) throws IOException, JSONException {
            Request.Builder builder = new Request.Builder()
                    .url(url + path)
                    .header("Authorization", "Bearer " + token);
            if (body != null) {
                // Vibepollo wants a CSRF token on every change, even with an API token
                if (csrfToken == null) {
                    csrfToken = new JSONObject(call("GET", "/api/csrf-token", null)).getString("csrf_token");
                }
                builder.header("X-CSRF-Token", csrfToken);
                builder.method(method, RequestBody.create(body, MediaType.parse("application/json")));
            }
            try (Response response = client.newCall(builder.build()).execute()) {
                String reply = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    throw new IOException(method + " " + path + ": HTTP " + response.code());
                }
                return reply;
            }
        }

        JSONArray readApps() throws IOException, JSONException {
            JSONArray apps = new JSONObject(call("GET", "/api/apps", null)).getJSONArray("apps");
            Map<String, ControllerType> read = new HashMap<>();
            for (int i = 0; i < apps.length(); i++) {
                JSONObject app = apps.getJSONObject(i);
                String value = app.optString("gamepad");
                if (!value.isEmpty()) {
                    read.put(key(app.optString("name")), ControllerType.fromValue(value));
                }
            }
            types = read;
            loaded = true;
            return apps;
        }
    }
}
