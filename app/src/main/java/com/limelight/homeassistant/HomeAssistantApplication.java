package com.limelight.homeassistant;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import com.limelight.AppView;
import com.limelight.PcView;

/** Shows the controller reminder whenever the app is opened, but not when moving around inside it */
public class HomeAssistantApplication extends Application implements Application.ActivityLifecycleCallbacks {
    private int startedActivities = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    @Override
    public void onActivityStarted(final Activity activity) {
        boolean opened = startedActivities++ == 0;

        // Launches from Home Assistant or a shortcut show their own, as they have to wait for it
        if (opened && (activity instanceof PcView || activity instanceof AppView)) {
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        reminder = ControllerReminder.show(activity, null);
                        reminderActivity = activity;
                    }
                }
            });
        }
    }

    private ControllerReminder reminder;
    private Activity reminderActivity;

    @Override
    public void onActivityStopped(Activity activity) {
        startedActivities--;
        if (activity == reminderActivity) {
            // Opening the app again will show a new one
            reminder.close();
            reminder = null;
            reminderActivity = null;
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
