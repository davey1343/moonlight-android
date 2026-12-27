package com.limelight.homeassistant;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.limelight.R;

import java.io.File;

/**
 * Shown while a game starts: its cover, its name, what's happening and which controller it will use.
 * Once the stream is up it's replaced by a small pill at the bottom for a few seconds.
 *
 * It's a dialog, so controller presses don't reach the stream before it's ready. Back cancels the launch.
 */
public class LaunchCard {
    private static final long PILL_MS = 10000;

    private final Dialog dialog;
    private final TextView status;

    public LaunchCard(final Activity activity, String appName, ControllerType type, File cover) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackground(Ui.rounded(activity, 0xFF121212, 14));
        card.setPadding(Ui.dp(activity, 32), Ui.dp(activity, 22), Ui.dp(activity, 32), Ui.dp(activity, 22));
        card.setMinimumWidth(Ui.dp(activity, 340));

        if (cover != null && cover.exists()) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(cover.getPath(), options);
            options.inJustDecodeBounds = false;
            options.inSampleSize = Math.max(1, options.outHeight / 700);
            ImageView image = new ImageView(activity);
            image.setImageBitmap(BitmapFactory.decodeFile(cover.getPath(), options));
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Ui.dp(activity, 180), Ui.dp(activity, 240));
            params.bottomMargin = Ui.dp(activity, 12);
            card.addView(image, params);
        }

        if (appName != null) {
            TextView title = Ui.text(activity, appName, 22, 0xFFC8C8C8);
            title.setMaxWidth(Ui.dp(activity, 480));
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(title, Ui.wrap());
        }

        LinearLayout statusRow = new LinearLayout(activity);
        statusRow.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(activity, null, android.R.attr.progressBarStyleSmall);
        LinearLayout.LayoutParams spinnerParams = Ui.wrap();
        spinnerParams.rightMargin = Ui.dp(activity, 8);
        statusRow.addView(spinner, spinnerParams);
        status = Ui.text(activity, "", 14, 0xFF9A9A9A);
        statusRow.addView(status, Ui.wrap());
        addRow(activity, card, statusRow);

        addRow(activity, card, Ui.controllerRow(activity, type, 14, 42));
        addRow(activity, card, Ui.text(activity, activity.getString(R.string.ha_card_menu_hint), 12, 0xFF6E6E6E));

        FrameLayout backdrop = new FrameLayout(activity);
        backdrop.setBackgroundColor(0xFF000000);
        backdrop.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(backdrop);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(d -> activity.finish());
        dialog.show();
    }

    private static void addRow(Activity activity, LinearLayout card, View view) {
        LinearLayout.LayoutParams params = Ui.wrap();
        params.topMargin = Ui.dp(activity, 9);
        card.addView(view, params);
    }

    public void setMessage(String message) {
        status.setText(message);
    }

    public void dismiss() {
        if (dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    /** The small reminder at the bottom while the game starts */
    public static void showPill(Activity activity, FrameLayout parent, ControllerType type) {
        final LinearLayout pill = new LinearLayout(activity);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(Ui.rounded(activity, 0x99000000, 12));
        pill.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 7), Ui.dp(activity, 14), Ui.dp(activity, 7));
        pill.addView(Ui.controllerRow(activity, type, 12, 27), Ui.wrap());
        pill.addView(Ui.text(activity, activity.getString(R.string.ha_card_switch_hint), 12, 0xFF9A9A9A), Ui.wrap());

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.bottomMargin = Ui.dp(activity, 20);
        parent.addView(pill, params);
        pill.postDelayed(() -> {
            ViewGroup current = (ViewGroup) pill.getParent();
            if (current != null) {
                current.removeView(pill);
            }
        }, PILL_MS);
    }
}
