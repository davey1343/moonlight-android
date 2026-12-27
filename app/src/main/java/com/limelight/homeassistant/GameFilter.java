package com.limelight.homeassistant;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Shows only certain games on this screen. The PC gives every device the same list, so a child's screen
 * needs its own. Home Assistant supplies the names; with none, every game is shown.
 */
public class GameFilter {
    private static final String PREFS_NAME = "GameFilter";
    private static final String GAMES_PREF = "Games";

    private final Set<String> games = new HashSet<>();

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Ignores case, punctuation and symbols such as the trade mark sign */
    static String normalise(String name) {
        StringBuilder result = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                result.append(c);
            }
        }
        return result.toString();
    }

    static void save(Context context, Set<String> names) {
        Set<String> normalised = new HashSet<>();
        for (String name : names) {
            String value = normalise(name);
            if (!value.isEmpty()) {
                normalised.add(value);
            }
        }
        prefs(context).edit().putStringSet(GAMES_PREF, normalised).apply();
    }

    public void load(Context context) {
        games.clear();
        games.addAll(prefs(context).getStringSet(GAMES_PREF, new HashSet<String>()));
    }

    public boolean isAllowed(String appName) {
        return games.isEmpty() || (appName != null && games.contains(normalise(appName)));
    }
}
