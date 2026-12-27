package com.limelight.homeassistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import com.limelight.LimeLog;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Posts stream start/stats/stop events to a Home Assistant webhook, using the same JSON
 * as the LG webOS version. Does nothing until Home Assistant has supplied a URL.
 */
public class StreamReporter {
    private static final String PREFS_NAME = "HomeAssistant";
    private static final String REPORT_URL_PREF = "ReportUrl";

    private static final long STATS_INTERVAL_MS = 5000;
    private static final int TIMEOUT_MS = 3000;

    // One thread, so events arrive in order. The queue is bounded in case Home Assistant is down.
    private static final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1,
            10, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(16),
            new ThreadPoolExecutor.DiscardOldestPolicy());
    static {
        executor.allowCoreThreadTimeOut(true);
    }

    private final String url;
    private final String host;
    private final String app;

    private volatile boolean streaming;
    private volatile long lastStatsMs;
    private volatile boolean hud;

    public StreamReporter(Context context, String host, String app) {
        this.url = prefs(context).getString(REPORT_URL_PREF, null);
        this.host = host != null ? host : "";
        this.app = app != null ? app : "";
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Remembers the webhook, so streams started on the TV itself are reported too.
     * Any app or web page can open our link, so only home network addresses are accepted.
     */
    public static void saveReportUrl(Context context, String reportUrl) {
        if (!isHomeNetworkUrl(reportUrl)) {
            LimeLog.warning("Ignoring report URL that isn't on the home network");
            return;
        }
        prefs(context).edit().putString(REPORT_URL_PREF, reportUrl).apply();
    }

    static boolean isHomeNetworkUrl(String value) {
        try {
            URL parsed = new URL(value);
            String protocol = parsed.getProtocol();
            if ((!"http".equals(protocol) && !"https".equals(protocol)) || parsed.getUserInfo() != null) {
                return false;
            }

            // Only literal IPv4 addresses, as a host name could point anywhere
            String[] parts = parsed.getHost().split("\\.", -1);
            if (parts.length != 4) {
                return false;
            }
            int[] octets = new int[4];
            for (int i = 0; i < 4; i++) {
                if (!parts[i].matches("0|[1-9][0-9]{0,2}")) {
                    return false;
                }
                octets[i] = Integer.parseInt(parts[i]);
                if (octets[i] > 255) {
                    return false;
                }
            }
            return octets[0] == 10 ||
                    (octets[0] == 172 && octets[1] >= 16 && octets[1] <= 31) ||
                    (octets[0] == 192 && octets[1] == 168);
        } catch (IOException e) {
            return false;
        }
    }

    public boolean isActive() {
        return streaming && url != null;
    }

    /** Whether the performance bar is showing, so Home Assistant's switch matches */
    public void setHud(boolean hud) {
        this.hud = hud;
    }

    /** Asks Home Assistant to shut the PC down. Returns false if there's no link to it. */
    public boolean requestPcShutdown() {
        if (url == null) {
            return false;
        }
        send("pc_shutdown", null, null);
        return true;
    }

    public void streamStarted() {
        streaming = true;
        lastStatsMs = 0;
        send("start", null, null);
    }

    public void streamStopped(String reason) {
        if (!streaming) {
            return;
        }
        streaming = false;
        send("stop", null, reason);
    }

    public void pushStats(StreamStats stats) {
        long now = SystemClock.elapsedRealtime();
        if (!isActive() || (lastStatsMs != 0 && now - lastStatsMs < STATS_INTERVAL_MS)) {
            return;
        }
        lastStatsMs = now;
        send("stats", stats, null);
    }

    private static double round(float value) {
        // JSON has no NaN or infinity
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return 0;
        }
        return Math.round(value * 100) / 100.0;
    }

    private void send(String event, StreamStats stats, String reason) {
        if (url == null) {
            return;
        }

        final byte[] body;
        try {
            JSONObject json = new JSONObject();
            json.put("event", event);
            json.put("host", host);
            json.put("app", app);
            json.put("client", "android");
            json.put("hud", hud);
            if (reason != null) {
                json.put("reason", reason);
            }
            if (stats != null) {
                json.put("width", stats.width);
                json.put("height", stats.height);
                json.put("format", stats.format);
                json.put("fps", round(stats.fps));
                json.put("bitrate_mbps", round(stats.bitrateMbps));
                json.put("latency_ms", round(stats.getTotalLatencyMs()));
                json.put("rtt_ms", stats.rttMs);
                json.put("rtt_variance_ms", stats.rttVarianceMs);
                json.put("host_ms", round(stats.hostMs));
                json.put("decode_ms", round(stats.decodeMs));
                json.put("drops_pct", round(stats.dropsPct));
            }
            body = json.toString().getBytes(StandardCharsets.UTF_8);
        } catch (JSONException e) {
            e.printStackTrace();
            return;
        }

        executor.execute(new Runnable() {
            @Override
            public void run() {
                post(body);
            }
        });
    }

    private void post(byte[] body) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(body.length);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body);
            }
            int code = conn.getResponseCode();
            if (code >= 300) {
                LimeLog.warning("Home Assistant report failed: HTTP " + code);
            }
        } catch (IOException e) {
            LimeLog.warning("Home Assistant report failed: " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
