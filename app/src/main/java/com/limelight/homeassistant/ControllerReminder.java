package com.limelight.homeassistant;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import com.limelight.R;

/**
 * Full screen reminder of how to switch the controller to this monitor.
 * It stays up until Cross on the controller, or OK on the remote, is pressed.
 */
public class ControllerReminder {
    private final Dialog dialog;

    private ControllerReminder(Dialog dialog) {
        this.dialog = dialog;
    }

    /** Must be called on the UI thread. onDismissed isn't called if it's closed with close(). */
    public static ControllerReminder show(final Activity activity, final Runnable onDismissed) {
        final ReminderView view = new ReminderView(activity);
        final Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setCancelable(false);
        dialog.setContentView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final Runnable dismiss = new Runnable() {
            @Override
            public void run() {
                if (dialog.isShowing()) {
                    dialog.dismiss();
                    if (onDismissed != null) {
                        onDismissed.run();
                    }
                }
            }
        };

        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            private int pressedKey = KeyEvent.KEYCODE_UNKNOWN;

            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (!isDismissKey(keyCode)) {
                    // Leave volume and so on to the system
                    return false;
                }
                // Only count a whole press made on this screen, not the end of the one that opened the app
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    pressedKey = keyCode;
                } else if (event.getAction() == KeyEvent.ACTION_UP && pressedKey == keyCode) {
                    dismiss.run();
                }
                return true;
            }
        });
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss.run();
            }
        });

        dialog.show();
        return new ControllerReminder(dialog);
    }

    private static boolean isDismissKey(int keyCode) {
        // Square isn't here, as he'll still be holding it when the controller connects
        return keyCode == KeyEvent.KEYCODE_BUTTON_A ||
                keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                keyCode == KeyEvent.KEYCODE_ENTER ||
                keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    public void close() {
        if (dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    private static boolean isControllerConnected() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            // Some TV remotes claim to be gamepads, so check for a stick too
            if (device != null && !device.isVirtual() &&
                    (device.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD &&
                    device.getMotionRange(MotionEvent.AXIS_X, InputDevice.SOURCE_JOYSTICK) != null) {
                return true;
            }
        }
        return false;
    }

    @SuppressLint("ViewConstructor")
    private static class ReminderView extends View {
        private final ControllerReminderArt art = new ControllerReminderArt();
        private final long startMs = SystemClock.uptimeMillis();
        private long lastCheckMs;
        private boolean connected;

        ReminderView(Context context) {
            super(context);
            art.title = context.getString(R.string.ha_reminder_title);
            art.step1 = context.getString(R.string.ha_reminder_step1);
            art.step2 = context.getString(R.string.ha_reminder_step2);
            art.step3 = context.getString(R.string.ha_reminder_step3);
            art.switched = context.getString(R.string.ha_reminder_switched);
            art.connected = context.getString(R.string.ha_reminder_connected);
            art.dismissHint = context.getString(R.string.ha_reminder_dismiss);
            art.squareTarget = context.getString(R.string.ha_reminder_square);
            art.crossTarget = context.getString(R.string.ha_reminder_cross);
            art.triangleTarget = context.getString(R.string.ha_reminder_triangle);
            art.circleTarget = context.getString(R.string.ha_reminder_circle);
            setContentDescription(art.title + ". " + art.step1 + ". " + art.step2 + ". " + art.step3 + ". " + art.dismissHint);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            long now = SystemClock.uptimeMillis();
            if (lastCheckMs == 0 || now - lastCheckMs > 500) {
                lastCheckMs = now;
                connected = isControllerConnected();
            }

            canvas.drawColor(0xFF0E1116);
            float scale = Math.min(getWidth() / (float)ControllerReminderArt.WIDTH,
                    getHeight() / (float)ControllerReminderArt.HEIGHT);
            canvas.save();
            canvas.translate((getWidth() - ControllerReminderArt.WIDTH * scale) / 2,
                    (getHeight() - ControllerReminderArt.HEIGHT * scale) / 2);
            canvas.scale(scale, scale);
            art.draw(canvas, now - startMs, connected);
            canvas.restore();

            postInvalidateOnAnimation();
        }
    }
}
