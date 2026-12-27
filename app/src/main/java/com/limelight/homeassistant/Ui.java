package com.limelight.homeassistant;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for the screens built in code */
class Ui {
    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    static GradientDrawable rounded(Context context, int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    static TextView text(Context context, CharSequence value, float sp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** "[badge] DualSense controller" */
    static LinearLayout controllerRow(Context context, ControllerType type, float sp, float badgeWidthDp) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        if (type.badge != 0) {
            ImageView badge = new ImageView(context);
            badge.setImageResource(type.badge);
            badge.setAlpha(0.5f);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(context, badgeWidthDp), dp(context, badgeWidthDp * 2 / 3));
            params.rightMargin = dp(context, 8);
            row.addView(badge, params);
        }
        row.addView(text(context, type.label + " controller", sp, 0xFF9A9A9A), wrap());
        return row;
    }
}
