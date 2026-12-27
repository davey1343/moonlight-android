package com.limelight.homeassistant;

import android.content.Intent;
import android.net.Uri;

import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;

import java.util.List;
import java.util.Locale;

/**
 * A launch request from Home Assistant, sent as a link:
 * moonlight-ha://launch?host=BEAST&app=Fortnite&report_url=http%3A%2F%2F192.168.1.133%3A8123%2Fapi%2Fwebhook%2F...
 *
 * host is optional if only one PC is saved. Without app, the PC's game list is opened.
 */
public class RemoteLaunch {
    public static final String SCHEME = "moonlight-ha";

    /** How long to keep waiting for a PC that is still booting or waking up */
    public static final long HOST_WAIT_MS = 3 * 60 * 1000;

    public final String host;
    public final String appName;
    public final String reportUrl;

    private RemoteLaunch(String host, String appName, String reportUrl) {
        this.host = host;
        this.appName = appName;
        this.reportUrl = reportUrl;
    }

    /** Returns null if the intent isn't a Home Assistant launch link */
    public static RemoteLaunch fromIntent(Intent intent) {
        Uri uri = intent != null ? intent.getData() : null;
        if (uri == null || !uri.isHierarchical() || !SCHEME.equalsIgnoreCase(uri.getScheme())) {
            return null;
        }
        return new RemoteLaunch(clean(uri.getQueryParameter("host")),
                clean(uri.getQueryParameter("app")),
                clean(uri.getQueryParameter("report_url")));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        value = value.trim();
        return value.isEmpty() ? null : value;
    }

    /** Finds the requested PC by name or UUID, ignoring case. Returns null if there's no clear match. */
    public ComputerDetails findComputer(List<ComputerDetails> computers) {
        if (host == null) {
            return computers.size() == 1 ? computers.get(0) : null;
        }
        for (ComputerDetails computer : computers) {
            if (host.equalsIgnoreCase(computer.name) || host.equalsIgnoreCase(computer.uuid)) {
                return computer;
            }
        }
        return null;
    }

    /** Finds an app by exact name, then ignoring case, then ignoring punctuation and symbols such as (TM) */
    public static NvApp findApp(List<NvApp> apps, String name) {
        for (NvApp app : apps) {
            if (name.equals(app.getAppName())) {
                return app;
            }
        }
        for (NvApp app : apps) {
            if (name.equalsIgnoreCase(app.getAppName())) {
                return app;
            }
        }
        String simpleName = simplify(name);
        if (simpleName.isEmpty()) {
            return null;
        }
        for (NvApp app : apps) {
            if (simpleName.equals(simplify(app.getAppName()))) {
                return app;
            }
        }
        return null;
    }

    static String simplify(String name) {
        if (name == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
