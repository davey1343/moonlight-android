package com.limelight.homeassistant;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Locale;

/** One dim line of stats at the top of the screen. Same look and limits as the LG version. */
public class PerformanceBar {
    private static final int TEXT = 0xFF6B6B6B;
    private static final int WARN = 0xFF9A7A3A;
    private static final int BAD = 0xFF9A4545;

    // Move it a little every couple of minutes, so the same pixels aren't lit for hours
    private static final long SHIFT_MS = 120 * 1000;
    private static final int[][] SHIFTS = {{0, 0}, {6, 2}, {-6, 4}, {3, 6}, {-3, 2}, {8, 4}, {-8, 6}, {0, 4}};

    private final TextView view;
    private boolean enabled;
    private int shift;

    public PerformanceBar(final Context context, FrameLayout parent) {
        view = Ui.text(context, "\u2026", 9, TEXT);
        view.setBackground(Ui.rounded(context, 0x33000000, 20));
        view.setPadding(Ui.dp(context, 7), Ui.dp(context, 1), Ui.dp(context, 7), Ui.dp(context, 1));
        view.setLetterSpacing(0.05f);
        view.setVisibility(View.GONE);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = Ui.dp(context, 4);
        parent.addView(view, params);

        view.postDelayed(new Runnable() {
            @Override
            public void run() {
                shift = (shift + 1) % SHIFTS.length;
                view.setTranslationX(SHIFTS[shift][0]);
                view.setTranslationY(SHIFTS[shift][1]);
                view.postDelayed(this, SHIFT_MS);
            }
        }, SHIFT_MS);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        view.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    static String resolutionName(int height) {
        return height >= 2160 ? "4K" : height + "p";
    }

    public void update(StreamStats stats) {
        if (!enabled) {
            return;
        }
        float latency = stats.getTotalLatencyMs();
        int color = 0;
        if (latency >= 80 || stats.dropsPct >= 5) {
            color = BAD;
        } else if (latency >= 40 || stats.dropsPct >= 1) {
            color = WARN;
        }

        SpannableStringBuilder text = new SpannableStringBuilder();
        append(text, String.format(Locale.ROOT, "%.0f ms", latency), color);
        append(text, String.format(Locale.ROOT, "   %.0f fps   %.0f Mb/s   %s %s", stats.fps, stats.bitrateMbps,
                resolutionName(stats.height), stats.format), 0);
        if (color != 0) {
            // Only show the detail when something's wrong. The menu has the full list.
            append(text, String.format(Locale.ROOT, "   net %d ms  drops %.1f%%", stats.rttMs, stats.dropsPct), color);
        }
        view.setText(text);
    }

    private static void append(SpannableStringBuilder text, String value, int color) {
        int start = text.length();
        text.append(value);
        if (color != 0) {
            text.setSpan(new ForegroundColorSpan(color), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}
