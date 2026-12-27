package com.limelight.homeassistant;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Draws the "switch your controller" reminder: a simple gamepad where Square is held first,
 * then PS as well, next to a list of what each button switches to. Kept apart from the View so it's easy to preview.
 */
class ControllerReminderArt {
    static final int WIDTH = 1280;
    static final int HEIGHT = 720;

    // One loop of the animation
    static final long LOOP_MS = 9000;
    private static final long SQUARE_MS = 900;
    private static final long PS_MS = 2600;
    private static final long HOLD_START_MS = 4000;
    private static final long HOLD_END_MS = 7000;

    private static final int BACKGROUND = 0xFF0E1116;
    private static final int BODY = 0xFF1C222B;
    private static final int OUTLINE = 0xFF4A5564;
    private static final int PART = 0xFF2A323E;
    private static final int TEXT = 0xFFE8ECF1;
    private static final int TEXT_DIM = 0xFF8D97A5;
    private static final int UNUSED = 0xFF4A5564;
    private static final int ACCENT = 0xFF4FC3F7;
    private static final int GOOD = 0xFF81C784;

    static final int SQUARE = 0, CROSS = 1, TRIANGLE = 2, CIRCLE = 3;

    // Positions of the parts that get held
    private static final float SQUARE_X = 538, SQUARE_Y = 318;
    private static final float PS_X = 400, PS_Y = 410;

    String title = "", step1 = "", step2 = "", step3 = "", switched = "", connected = "", dismissHint = "";
    String squareTarget = "", crossTarget = "", triangleTarget = "", circleTarget = "";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    void draw(Canvas c, long timeMs, boolean controllerConnected) {
        long t = timeMs % LOOP_MS;
        boolean done = t >= HOLD_END_MS;
        boolean squareHeld = t >= SQUARE_MS && !done;
        boolean psHeld = t >= PS_MS && !done;
        int step = done ? 4 : t >= HOLD_START_MS ? 3 : t >= PS_MS ? 2 : 1;
        float progress = Math.max(0, Math.min(1, (t - HOLD_START_MS) / (float)(HOLD_END_MS - HOLD_START_MS)));

        c.drawColor(BACKGROUND);
        text(c, title, WIDTH / 2f, 92, 44, TEXT, Paint.Align.CENTER, true);

        drawController(c, t, step, squareHeld, psHeld, progress);

        drawTarget(c, SQUARE, squareTarget, 232, true);
        drawTarget(c, CROSS, crossTarget, 322, false);
        drawTarget(c, TRIANGLE, triangleTarget, 412, false);
        drawTarget(c, CIRCLE, circleTarget, 502, false);

        if (done) {
            text(c, switched, WIDTH / 2f, 608, 34, GOOD, Paint.Align.CENTER, true);
        } else {
            drawStep(c, 1, step1, 80, 320, step);
            drawStep(c, 2, step2, 420, 400, step);
            drawStep(c, 3, step3, 840, 360, step);
        }

        if (controllerConnected) {
            text(c, connected, WIDTH / 2f, 664, 24, GOOD, Paint.Align.CENTER, false);
        }
        text(c, dismissHint, WIDTH / 2f, 700, 24, TEXT_DIM, Paint.Align.CENTER, false);
    }

    /** One of the three numbered steps along the bottom. Finished steps go green. */
    private void drawStep(Canvas c, int number, String label, float x, float width, int currentStep) {
        boolean current = number == currentStep;
        boolean finished = number < currentStep;
        rect.set(x, 566, x + width, 630);
        fill(current ? 0xFF15303D : BODY);
        c.drawRoundRect(rect, 18, 18, paint);
        if (current) {
            stroke(ACCENT, 3);
            c.drawRoundRect(rect, 18, 18, paint);
        }
        badge(c, number, x + 38, 598, 18, current ? ACCENT : finished ? GOOD : UNUSED);
        text(c, label, x + 70, 607, 26, current ? TEXT : TEXT_DIM, Paint.Align.LEFT, current);
    }

    private void badge(Canvas c, int number, float x, float y, float radius, int color) {
        fill(color);
        c.drawCircle(x, y, radius, paint);
        text(c, String.valueOf(number), x, y + radius * 0.4f, radius * 1.2f, BACKGROUND, Paint.Align.CENTER, true);
    }

    private void drawController(Canvas c, long t, int step, boolean squareHeld, boolean psHeld, float progress) {
        boolean done = step == 4;
        // Body with two grips
        path.reset();
        path.moveTo(230, 206);
        path.cubicTo(290, 186, 510, 186, 570, 206);
        path.cubicTo(640, 226, 672, 330, 690, 440);
        path.cubicTo(700, 520, 650, 560, 606, 510);
        path.cubicTo(576, 474, 556, 452, 520, 452);
        path.lineTo(280, 452);
        path.cubicTo(244, 452, 224, 474, 194, 510);
        path.cubicTo(150, 560, 100, 520, 110, 440);
        path.cubicTo(128, 330, 160, 226, 230, 206);
        path.close();
        fill(BODY);
        c.drawPath(path, paint);
        stroke(OUTLINE, 3);
        c.drawPath(path, paint);

        // Centre panel, with a light strip under it that flashes once the switch is made
        rect.set(310, 214, 490, 312);
        fill(PART);
        c.drawRoundRect(rect, 14, 14, paint);
        boolean lightOn = !done || ((t - HOLD_END_MS) / 220) % 2 == 0 || t - HOLD_END_MS > 1100;
        rect.set(322, 320, 478, 326);
        fill(done ? (lightOn ? GOOD : PART) : PART);
        c.drawRoundRect(rect, 3, 3, paint);

        // D-pad
        fill(PART);
        rect.set(176, 306, 256, 330);
        c.drawRoundRect(rect, 6, 6, paint);
        rect.set(204, 278, 228, 358);
        c.drawRoundRect(rect, 6, 6, paint);

        // Sticks
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? 312 : 488;
            fill(PART);
            c.drawCircle(x, 394, 36, paint);
            stroke(OUTLINE, 3);
            c.drawCircle(x, 394, 25, paint);
        }

        // Face buttons, in their real places
        faceButton(c, TRIANGLE, 584, 272, false, 0);
        faceButton(c, CIRCLE, 630, 318, false, 0);
        faceButton(c, CROSS, 584, 364, false, 0);
        faceButton(c, SQUARE, SQUARE_X, SQUARE_Y, squareHeld, progress);
        if (!done) {
            badge(c, 1, SQUARE_X - 25, SQUARE_Y - 31, 14, step == 1 ? ACCENT : GOOD);
        }

        // PS button
        fill(psHeld ? ACCENT : PART);
        c.drawCircle(PS_X, PS_Y, psHeld ? 15 : 17, paint);
        text(c, "PS", PS_X, PS_Y + 6, 16, psHeld ? BACKGROUND : TEXT, Paint.Align.CENTER, true);
        if (psHeld) {
            ring(c, PS_X, PS_Y, 25, progress);
        }
        if (step == 2 || step == 3) {
            badge(c, 2, PS_X - 22, PS_Y - 30, 14, step == 2 ? ACCENT : GOOD);
        }

        // Seconds held so far
        if (step == 3) {
            int seconds = Math.min(3, (int)(progress * 3) + 1);
            text(c, String.valueOf(seconds), 400, 282, 56, ACCENT, Paint.Align.CENTER, true);
        } else if (done) {
            stroke(GOOD, 8);
            path.reset();
            path.moveTo(376, 262);
            path.lineTo(394, 282);
            path.lineTo(428, 242);
            c.drawPath(path, paint);
        }
    }

    private void faceButton(Canvas c, int shape, float x, float y, boolean pressed, float progress) {
        fill(pressed ? ACCENT : PART);
        c.drawCircle(x, y, pressed ? 21 : 23, paint);
        shape(c, shape, x, y, 9, pressed ? BACKGROUND : (shape == CIRCLE ? UNUSED : TEXT), 3);
        if (pressed) {
            ring(c, x, y, 31, progress);
        }
    }

    /** Fills up clockwise from the top while the buttons are held */
    private void ring(Canvas c, float x, float y, float radius, float progress) {
        stroke(PART, 6);
        c.drawCircle(x, y, radius, paint);
        stroke(ACCENT, 6);
        rect.set(x - radius, y - radius, x + radius, y + radius);
        c.drawArc(rect, -90, 360 * progress, false, paint);
    }

    private void drawTarget(Canvas c, int shape, String label, float y, boolean highlighted) {
        boolean unused = shape == CIRCLE;
        rect.set(780, y - 36, 1200, y + 36);
        fill(highlighted ? 0xFF15303D : BODY);
        c.drawRoundRect(rect, 18, 18, paint);
        if (highlighted) {
            stroke(ACCENT, 3);
            c.drawRoundRect(rect, 18, 18, paint);
        }
        int color = highlighted ? ACCENT : (unused ? UNUSED : TEXT);
        shape(c, shape, 830, y, 14, color, 4);
        text(c, label, 878, y + 10, 30, unused ? UNUSED : TEXT, Paint.Align.LEFT, highlighted);
    }

    private void shape(Canvas c, int shape, float x, float y, float r, int color, float width) {
        stroke(color, width);
        switch (shape) {
            case SQUARE:
                rect.set(x - r, y - r, x + r, y + r);
                c.drawRect(rect, paint);
                break;
            case CROSS:
                c.drawLine(x - r, y - r, x + r, y + r, paint);
                c.drawLine(x - r, y + r, x + r, y - r, paint);
                break;
            case TRIANGLE:
                path.reset();
                path.moveTo(x, y - r * 1.15f);
                path.lineTo(x + r * 1.1f, y + r * 0.8f);
                path.lineTo(x - r * 1.1f, y + r * 0.8f);
                path.close();
                c.drawPath(path, paint);
                break;
            default:
                c.drawCircle(x, y, r, paint);
                break;
        }
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
    }

    private void text(Canvas c, String value, float x, float y, float size, int color, Paint.Align align, boolean bold) {
        fill(color);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setFakeBoldText(bold);
        c.drawText(value, x, y, paint);
        paint.setFakeBoldText(false);
    }
}
