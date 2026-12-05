package com.acerting.jibwing;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** An on-screen analog stick for the gimbal. Holding or dragging away from the center turns it continuously, faster
 *  the farther the finger goes; a quick tap toward a side takes one small step; a tap in the middle stops it. */
public final class CameraStick extends View {
    interface Listener {
        /** Continuous turn at these rates, -1..1 of full speed (right and up are positive); 0, 0 stops. */
        void steer(double pan, double tilt);
        /** One small step: left, right, up or down. */
        void step(String direction);
        void stop();
    }

    // Below this deflection nothing turns, so a resting thumb does not drift the camera.
    private static final float DEAD_ZONE = .15f;
    // A touch shorter than this that did not drag is a tap; a longer one at the same spot is a hold.
    private static final long TAP_MS = 250;
    private static final float DRAG_START = .12f;
    private static final long STEER_EVERY_MS = 60;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
        knob = new Paint(Paint.ANTI_ALIAS_FLAG), mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private float knobX, knobY, downX, downY;
    private long downAt, steeredAt;
    private boolean dragging, steering;
    private final Runnable hold = () -> { if (downAt != 0 && !dragging) { dragging = true; steerTo(knobX, knobY, true); } };

    public CameraStick(Context context, AttributeSet attributes) {
        super(context, attributes);
        base.setColor(context.getColor(R.color.surface_raised));
        ring.setColor(context.getColor(R.color.stroke)); ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(dp(1));
        knob.setColor(context.getColor(R.color.accent));
        mark.setColor(context.getColor(R.color.text_secondary)); mark.setStrokeWidth(dp(2)); mark.setStrokeCap(Paint.Cap.ROUND);
        setClickable(true);
        setContentDescription(context.getString(R.string.camera_stick));
    }

    void listener(Listener value) { listener = value; }

    private float dp(float value) { return value * getResources().getDisplayMetrics().density; }
    private float radius() { return Math.min(getWidth(), getHeight()) / 2f - dp(4); }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = radius();
        canvas.drawCircle(cx, cy, r, base);
        canvas.drawCircle(cx, cy, r, ring);
        canvas.drawCircle(cx, cy, r * DEAD_ZONE + dp(6), ring);
        float tick = r * .82f, size = dp(7);
        // Four small chevrons show the directions.
        for (int[] d : new int[][] {{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            float x = cx + d[0] * tick, y = cy + d[1] * tick;
            float px = -d[1] * size, py = d[0] * size, bx = -d[0] * size, by = -d[1] * size;
            canvas.drawLine(x, y, x + bx + px, y + by + py, mark);
            canvas.drawLine(x, y, x + bx - px, y + by - py, mark);
        }
        knob.setAlpha(isEnabled() ? 255 : 90);
        canvas.drawCircle(cx + knobX * r, cy + knobY * r, r * .3f, knob);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || listener == null) return false;
        float r = radius(), x = (event.getX() - getWidth() / 2f) / r, y = (event.getY() - getHeight() / 2f) / r;
        float length = (float) Math.hypot(x, y);
        // A touch that starts in a corner, outside the stick's circle, belongs to the page: it scrolls instead of turning.
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && length * r > Math.min(getWidth(), getHeight()) / 2f) return false;
        if (length > 1) { x /= length; y /= length; }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                downAt = SystemClock.uptimeMillis(); downX = x; downY = y; dragging = false; steering = false;
                knobX = x; knobY = y; invalidate();
                postDelayed(hold, TAP_MS);
                return true;
            case MotionEvent.ACTION_MOVE:
                knobX = x; knobY = y; invalidate();
                if (!dragging && Math.hypot(x - downX, y - downY) > DRAG_START) dragging = true;
                if (dragging) steerTo(x, y, false);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                boolean tap = !dragging && event.getActionMasked() == MotionEvent.ACTION_UP
                    && SystemClock.uptimeMillis() - downAt < TAP_MS;
                downAt = 0; knobX = 0; knobY = 0; invalidate();
                if (steering) { steering = false; listener.steer(0, 0); }
                else if (tap) tapAt(downX, downY);
                return true;
            default:
                return true;
        }
    }

    // A stick disabled, hidden or removed mid-gesture gets no more touches: the turn must stop here.
    @Override public void setEnabled(boolean enabled) {
        if (!enabled && isEnabled()) cancelGesture();
        super.setEnabled(enabled);
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE) cancelGesture();
    }

    @Override protected void onDetachedFromWindow() {
        cancelGesture();
        super.onDetachedFromWindow();
    }

    private void cancelGesture() {
        removeCallbacks(hold);
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        downAt = 0; dragging = false; knobX = 0; knobY = 0; invalidate();
        if (steering) { steering = false; if (listener != null) listener.steer(0, 0); }
    }

    private void tapAt(float x, float y) {
        if (Math.hypot(x, y) < .35f) { listener.stop(); return; }
        listener.step(Math.abs(x) >= Math.abs(y) ? (x < 0 ? "left" : "right") : (y < 0 ? "up" : "down"));
    }

    /** The finger's deflection as turning rates: a squared curve gives fine control near the center. */
    private void steerTo(float x, float y, boolean now) {
        long at = SystemClock.uptimeMillis();
        if (!now && at - steeredAt < STEER_EVERY_MS) return;
        steeredAt = at; steering = true;
        listener.steer(rate(x), rate(-y));
    }

    static double rate(float deflection) {
        float magnitude = Math.abs(deflection);
        if (magnitude <= DEAD_ZONE) return 0;
        double scaled = (magnitude - DEAD_ZONE) / (1 - DEAD_ZONE);
        return Math.copySign(scaled * scaled, deflection);
    }
}
