package com.limelight.homeassistant;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.limelight.R;

import java.util.Locale;

/**
 * The menu opened with L1 + R1 + Create + Options while streaming, laid out like the LG version.
 * It's a dialog, so the controller moves around the menu rather than the game while it's open.
 */
public class StreamMenu {
    public interface Actions {
        void openKeyboard();
        void toggleMouseMode();
        void setStatsPinned(boolean pinned);
        void disconnect();
        void quitGame();
        /** Returns false if there's no Home Assistant link */
        boolean shutDownPc();
    }

    private static final long SHUTDOWN_ARM_MS = 5000;

    private final Activity activity;
    private final Dialog dialog;
    private final StatsPanel statsPanel;

    public StreamMenu(final Activity activity, final Actions actions, final boolean statsPinned,
                      final Runnable onClosed) {
        this.activity = activity;

        FrameLayout root = new FrameLayout(activity);
        int margin = Ui.dp(activity, 16);

        LinearLayout panels = new LinearLayout(activity);
        panels.setOrientation(LinearLayout.VERTICAL);
        statsPanel = new StatsPanel(activity);
        panels.addView(statsPanel.view);
        LinearLayout.LayoutParams shortcutParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shortcutParams.topMargin = Ui.dp(activity, 10);
        panels.addView(createShortcuts(), shortcutParams);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(Ui.dp(activity, 310),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
        panelParams.setMargins(margin, margin, margin, margin);
        root.addView(panels, panelParams);

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setGravity(Gravity.BOTTOM);
        buttons.setPadding(margin, Ui.dp(activity, 60), margin, margin);
        buttons.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.TRANSPARENT, Color.BLACK}));

        dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);

        addButton(buttons, R.string.ha_menu_keyboard, 0xFF2196F3, v -> {
            dialog.dismiss();
            actions.openKeyboard();
        });
        addButton(buttons, R.string.ha_menu_mouse, 0xFF4CAF50, v -> {
            dialog.dismiss();
            actions.toggleMouseMode();
        });
        final boolean[] pinned = {statsPinned};
        addButton(buttons, statsPinned ? R.string.ha_menu_unpin : R.string.ha_menu_pin, 0xFF546E7A, v -> {
            pinned[0] = !pinned[0];
            ((Button) v).setText(pinned[0] ? R.string.ha_menu_unpin : R.string.ha_menu_pin);
            actions.setStatsPinned(pinned[0]);
        });
        buttons.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1));
        addButton(buttons, R.string.ha_menu_disconnect, 0xFFFFA000, v -> {
            dialog.dismiss();
            actions.disconnect();
        });
        addButton(buttons, R.string.ha_menu_quit, 0xFFF44336, v -> {
            dialog.dismiss();
            actions.quitGame();
        });
        addButton(buttons, R.string.ha_menu_shutdown, 0xFFC62828, new View.OnClickListener() {
            private long armedAt;

            @Override
            public void onClick(final View v) {
                final Button button = (Button) v;
                long now = android.os.SystemClock.elapsedRealtime();
                if (armedAt == 0 || now - armedAt > SHUTDOWN_ARM_MS) {
                    armedAt = now;
                    button.setText(R.string.ha_menu_shutdown_again);
                    button.postDelayed(() -> {
                        if (armedAt == now) {
                            armedAt = 0;
                            button.setText(R.string.ha_menu_shutdown);
                        }
                    }, SHUTDOWN_ARM_MS);
                    return;
                }
                armedAt = 0;
                if (actions.shutDownPc()) {
                    dialog.dismiss();
                } else {
                    button.setText(R.string.ha_menu_no_ha);
                }
            }
        });
        root.addView(buttons, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> onClosed.run());
        dialog.setOnKeyListener((d, keyCode, event) -> handleKey(keyCode, event));
        if (dialog.getWindow() != null) {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            dialog.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
        dialog.show();
        buttons.getChildAt(0).requestFocus();
    }

    private int pressedKey = KeyEvent.KEYCODE_UNKNOWN;

    /** Cross presses a button, Circle goes back to the game. Moving around is left to Android. */
    private boolean handleKey(int keyCode, KeyEvent event) {
        boolean select = keyCode == KeyEvent.KEYCODE_BUTTON_A;
        boolean back = keyCode == KeyEvent.KEYCODE_BUTTON_B || keyCode == KeyEvent.KEYCODE_BACK;
        if (!select && !back) {
            // Stop Android turning these into other keys, such as Options into OK
            return KeyEvent.isGamepadButton(keyCode);
        }

        // Only count a whole press made in the menu
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            pressedKey = keyCode;
        } else if (event.getAction() == KeyEvent.ACTION_UP && pressedKey == keyCode) {
            pressedKey = KeyEvent.KEYCODE_UNKNOWN;
            if (back) {
                dialog.dismiss();
            } else if (dialog.getCurrentFocus() != null) {
                dialog.getCurrentFocus().performClick();
            }
        }
        return true;
    }

    public void updateStats(StreamStats stats) {
        statsPanel.update(stats);
    }

    public void dismiss() {
        if (dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    private void addButton(LinearLayout parent, int text, int color, View.OnClickListener listener) {
        Button button = new Button(activity);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 8), Ui.dp(activity, 14), Ui.dp(activity, 8));
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);

        GradientDrawable focused = Ui.rounded(activity, color, 8);
        focused.setStroke(Ui.dp(activity, 3), 0xFFE3F2FD);
        GradientDrawable normal = Ui.rounded(activity, color, 8);
        normal.setAlpha(190);
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, focused);
        background.addState(new int[]{}, normal);
        button.setBackground(background);
        button.setOnClickListener(listener);

        LinearLayout.LayoutParams params = Ui.wrap();
        params.rightMargin = Ui.dp(activity, 10);
        parent.addView(button, params);
    }

    private LinearLayout createShortcuts() {
        LinearLayout panel = createPanel(activity, activity.getString(R.string.ha_shortcuts_title));
        String[] rows = activity.getResources().getStringArray(R.array.ha_shortcuts);
        for (int i = 0; i + 1 < rows.length; i += 2) {
            addRow(activity, panel, rows[i], 0xFFB0B0B0).setText(rows[i + 1]);
        }
        TextView note = Ui.text(activity, activity.getString(R.string.ha_shortcuts_note), 11, 0xFF808080);
        note.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 4), Ui.dp(activity, 12), 0);
        panel.addView(note);
        return panel;
    }

    private static LinearLayout createPanel(Activity activity, String title) {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xB3000000);
        panel.setPadding(0, 0, 0, Ui.dp(activity, 8));
        TextView heading = Ui.text(activity, title, 14, Color.WHITE);
        heading.setBackgroundColor(0x33000000);
        heading.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 6), Ui.dp(activity, 12), Ui.dp(activity, 6));
        panel.addView(heading, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return panel;
    }

    private static TextView addRow(Activity activity, LinearLayout panel, String name, int nameColor) {
        LinearLayout row = new LinearLayout(activity);
        row.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 2), Ui.dp(activity, 12), 0);
        row.addView(Ui.text(activity, name, 12, nameColor), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = Ui.text(activity, "-", 12, Color.WHITE);
        value.setGravity(Gravity.RIGHT);
        row.addView(value, Ui.wrap());
        panel.addView(row);
        return value;
    }

    /** The full stats. Also used on its own when it's kept on screen while playing. */
    public static class StatsPanel {
        public final View view;
        private final TextView video, network, frameRate, bitrate, drops, host, decoder;

        public StatsPanel(Activity activity) {
            LinearLayout panel = createPanel(activity, activity.getString(R.string.ha_stats_title));
            view = panel;
            video = addRow(activity, panel, "Video", Color.WHITE);
            network = addRow(activity, panel, "Network round trip", Color.WHITE);
            frameRate = addRow(activity, panel, "Network frame rate", Color.WHITE);
            bitrate = addRow(activity, panel, "Bitrate", Color.WHITE);
            drops = addRow(activity, panel, "Network frame drop", Color.WHITE);
            host = addRow(activity, panel, "Host processing latency", Color.WHITE);
            decoder = addRow(activity, panel, "Decoder latency", Color.WHITE);
        }

        public void update(StreamStats stats) {
            video.setText(String.format(Locale.ROOT, "%s, %d\u00d7%d", stats.format, stats.width, stats.height));
            network.setText(String.format(Locale.ROOT, "%d ms (var. %d ms)", stats.rttMs, stats.rttVarianceMs));
            frameRate.setText(String.format(Locale.ROOT, "%.2f FPS", stats.fps));
            bitrate.setText(String.format(Locale.ROOT, "%.1f Mb/s", stats.bitrateMbps));
            drops.setText(String.format(Locale.ROOT, "%.2f%%", stats.dropsPct));
            host.setText(latency(stats.hostMs));
            decoder.setText(latency(stats.decodeMs));
        }

        private static String latency(float value) {
            return value < 0 ? "not available" : String.format(Locale.ROOT, "avg %.2f ms", value);
        }
    }
}
