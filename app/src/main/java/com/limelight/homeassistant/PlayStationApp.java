package com.limelight.homeassistant;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import com.limelight.R;
import com.limelight.utils.Dialog;

/** Opens Momiji, the open source app that streams the PS5 */
public class PlayStationApp {
    private static final String PACKAGE = "io.github.yazanj082.momiji";

    public static void open(Activity activity) {
        PackageManager pm = activity.getPackageManager();
        Intent intent = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            intent = pm.getLeanbackLaunchIntentForPackage(PACKAGE);
        }
        if (intent == null) {
            intent = pm.getLaunchIntentForPackage(PACKAGE);
        }

        if (intent != null) {
            try {
                activity.startActivity(intent);
                return;
            } catch (ActivityNotFoundException e) {
                e.printStackTrace();
            }
        }
        Dialog.displayDialog(activity, activity.getString(R.string.ha_playstation),
                activity.getString(R.string.ha_playstation_missing), false);
    }
}
