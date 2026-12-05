package app.morphe.extension.tvbrowser;

import android.app.Activity;
import android.app.Application;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.WeakHashMap;

/**
 * Makes a Chromium browser (Cromite) usable with a TV remote.
 *
 * On every screen of the app the D-pad moves an on-screen pointer:
 * - arrows move it, faster the longer they are held;
 * - OK taps where it points, and holding OK long-presses (the link menu);
 * - pushing it against the top or bottom of the screen scrolls the page, left and right edges
 *   scroll sideways; at the top of a page, Up simply moves it onto the address bar and toolbar;
 * - Back does what it always does (previous page);
 * - it fades out after a few seconds; the next arrow press brings it back where it was.
 * While the address bar is being edited, the arrows go to it as usual.
 *
 * While a text field has the keys, the selected item gets a bold outline instead, since
 * Chromium's own highlight is hard to see on a TV.
 *
 * Only active on Android TV devices or devices without a touchscreen.
 */
@SuppressWarnings("unused")
public final class TvBrowser {
    private static final String TAG = "MorpheTvBrowser";

    private static boolean registered;
    private static final WeakHashMap<Activity, Object> ATTACHED = new WeakHashMap<>();

    /** Called from the start of the browser activities' onCreate. */
    public static void onActivityCreated(final Activity activity) {
        try {
            if (!isTv(activity)) return;
            if (!registered) {
                registered = true;
                activity.getApplication().registerActivityLifecycleCallbacks(new Lifecycle());
            }
            // Wait until onCreate has finished, so the window's features are set before its decor view exists.
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    attach(activity);
                }
            });
        } catch (Throwable t) {
            Log.e(TAG, "onActivityCreated failed", t);
        }
    }

    private static void attach(Activity activity) {
        try {
            if (activity.isDestroyed() || ATTACHED.containsKey(activity)) return;
            ATTACHED.put(activity, new Pointer(activity, new Outline(activity)));
            Log.i(TAG, "attached to " + activity.getClass().getName());
        } catch (Throwable t) {
            Log.e(TAG, "attach failed", t);
        }
    }

    private static boolean isTv(Activity activity) {
        PackageManager pm = activity.getPackageManager();
        return pm.hasSystemFeature("android.software.leanback")
                || !pm.hasSystemFeature("android.hardware.touchscreen");
    }

    /** Attaches to every other screen of the app as it opens (settings, bookmarks, history...). */
    private static final class Lifecycle implements Application.ActivityLifecycleCallbacks {
        @Override public void onActivityCreated(Activity a, Bundle b) { }
        @Override public void onActivityStarted(Activity a) { }
        @Override public void onActivityResumed(Activity a) { attach(a); }
        @Override public void onActivityPaused(Activity a) { }
        @Override public void onActivityStopped(Activity a) { }
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
        @Override public void onActivityDestroyed(Activity a) {
            Object p = ATTACHED.remove(a);
            if (p instanceof Pointer) ((Pointer) p).dispose();
        }
    }

    // ---- outline ------------------------------------------------------------------

    /** A bold outline around the focused view of one window. */
    static final class Outline implements ViewTreeObserver.OnGlobalFocusChangeListener,
            ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnWindowFocusChangeListener {
        private final View decor;
        private final GradientDrawable drawable;
        private final int pad;
        private final int[] loc = new int[2];
        private View focused;
        private boolean shown;
        private boolean suppressed;
        /** A menu or dialog is over this screen: it draws its own selection. */
        private boolean covered;
        private int lastL, lastT, lastR, lastB;

        Outline(Activity activity) {
            decor = activity.getWindow().getDecorView();
            float density = activity.getResources().getDisplayMetrics().density;
            pad = Math.round(2 * density);
            drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.RECTANGLE);
            drawable.setCornerRadius(8 * density);
            drawable.setStroke(Math.round(3 * density), 0xFF4FC3F7);
            drawable.setColor(0x224FC3F7);
            ViewTreeObserver vto = decor.getViewTreeObserver();
            vto.addOnGlobalFocusChangeListener(this);
            vto.addOnPreDrawListener(this);
            vto.addOnWindowFocusChangeListener(this);
            focused = decor.findFocus();
        }

        /** Hides the outline while the pointer is in charge, and brings it back after. */
        void setSuppressed(boolean s) {
            if (suppressed == s) return;
            suppressed = s;
            update();
        }

        @Override
        public void onGlobalFocusChanged(View oldFocus, View newFocus) {
            focused = newFocus;
            update();
        }

        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            covered = !hasFocus;
            update();
        }

        @Override
        public boolean onPreDraw() {
            if (shown || focused != null) update();
            return true;
        }

        private void update() {
            try {
                View f = focused;
                boolean show = !suppressed && !covered && f != null && f != decor && f.isAttachedToWindow() && f.isShown()
                        && f.getWidth() > 0 && f.getWidth() < decor.getWidth() * 0.95f
                        && f.getHeight() < decor.getHeight() * 0.9f;
                if (!show) {
                    if (shown) {
                        decor.getOverlay().remove(drawable);
                        shown = false;
                    }
                    return;
                }
                f.getLocationInWindow(loc);
                int l = loc[0] - pad, t = loc[1] - pad;
                int r = loc[0] + f.getWidth() + pad, b = loc[1] + f.getHeight() + pad;
                if (!shown) {
                    decor.getOverlay().add(drawable);
                    shown = true;
                    lastL = Integer.MIN_VALUE;
                }
                if (l != lastL || t != lastT || r != lastR || b != lastB) {
                    lastL = l; lastT = t; lastR = r; lastB = b;
                    drawable.setBounds(l, t, r, b);
                    drawable.invalidateSelf();
                }
            } catch (Throwable t) {
                Log.e(TAG, "outline failed", t);
            }
        }
    }

    // ---- pointer ------------------------------------------------------------------

    /**
     * The D-pad pointer of one screen. The dot is drawn in a window of its own, just above the
     * screen's window, that can't take touches or keys: the page is a separate surface that
     * covers anything drawn in the screen's own window.
     */
    static final class Pointer implements Runnable, ViewTreeObserver.OnWindowFocusChangeListener {
        private static final int UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8;
        private static final long FRAME_MS = 16;
        private static final long HIDE_AFTER_MS = 6000;
        private static final long SCROLL_EVERY_MS = 50;

        private final Activity activity;
        private final Outline outline;
        private final View decor;
        private final float density;
        private final int radius;
        private final GradientDrawable dot;
        private final Handler handler = new Handler(Looper.getMainLooper());
        /** The dot's window: a transparent view the size of the screen. */
        private View layer;
        private boolean layerAdded;

        private float x = -1, y = -1;
        private int held;
        private long heldSince;
        private long lastScroll;
        private long lastKey;
        private boolean visible;
        /** Pressing OK: a touch is down at the pointer. */
        private boolean touching;
        private long touchDownTime;

        /** After a click: if it opened the keyboard on a text field, get out of the way. */
        private final Runnable checkEditing = new Runnable() {
            @Override
            public void run() {
                if (editingText()) {
                    setVisible(false);
                    outline.setSuppressed(false);
                }
            }
        };

        private final Runnable hide = new Runnable() {
            @Override
            public void run() {
                if (held == 0 && !touching) setVisible(false);
            }
        };

        Pointer(Activity activity, Outline outline) {
            this.activity = activity;
            this.outline = outline;
            this.decor = activity.getWindow().getDecorView();
            this.density = activity.getResources().getDisplayMetrics().density;
            this.radius = Math.round(9 * density);
            dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(0xF0FFFFFF);
            dot.setStroke(Math.round(2.5f * density), 0xFF202020);
            decor.getViewTreeObserver().addOnWindowFocusChangeListener(this);
            installKeyHook();
        }

        private void installKeyHook() {
            final Window window = activity.getWindow();
            final Window.Callback original = window.getCallback();
            if (original == null) return;
            InvocationHandler h = new InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                    if (args != null && args.length == 1 && args[0] instanceof KeyEvent
                            && "dispatchKeyEvent".equals(method.getName())) {
                        try {
                            if (handleKey((KeyEvent) args[0])) return Boolean.TRUE;
                        } catch (Throwable t) {
                            Log.e(TAG, "key handling failed", t);
                        }
                    }
                    try {
                        return method.invoke(original, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
            };
            window.setCallback((Window.Callback) Proxy.newProxyInstance(
                    TvBrowser.class.getClassLoader(), new Class<?>[]{Window.Callback.class}, h));
        }

        /** The address bar (an Android text field) is being edited: leave the arrows to it. */
        private boolean editingText() {
            View f = decor.findFocus();
            return f instanceof android.widget.TextView && f.onCheckIsTextEditor();
        }

        private static int direction(int code) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP: return UP;
                case KeyEvent.KEYCODE_DPAD_DOWN: return DOWN;
                case KeyEvent.KEYCODE_DPAD_LEFT: return LEFT;
                case KeyEvent.KEYCODE_DPAD_RIGHT: return RIGHT;
                default: return 0;
            }
        }

        private static boolean isOk(int code) {
            return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                    || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        }

        boolean handleKey(KeyEvent e) {
            int code = e.getKeyCode();
            int dir = direction(code);
            boolean ok = isOk(code);
            if (dir == 0 && !ok) return false;
            boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
            boolean up = e.getAction() == KeyEvent.ACTION_UP;

            // Let go of a key we were handling: always ours, even if focus moved meanwhile.
            if (up && dir != 0 && (held & dir) != 0) {
                held &= ~dir;
                scheduleHide();
                return true;
            }
            if (up && ok && touching) {
                touch(MotionEvent.ACTION_UP);
                touching = false;
                dot.setColor(0xF0FFFFFF);
                dot.invalidateSelf();
                scheduleHide();
                handler.postDelayed(checkEditing, 400);
                return true;
            }
            if (!down) return false;
            if (editingText()) {
                setVisible(false);
                outline.setSuppressed(false);
                return false;
            }
            outline.setSuppressed(true);
            lastKey = SystemClock.uptimeMillis();
            handler.removeCallbacks(hide);

            if (!visible) {
                // The first press only brings the pointer back, where it was.
                setVisible(true);
                if (e.getRepeatCount() == 0 && !ok) {
                    if (dir != 0) held |= dir;
                    heldSince = lastKey + 250; // a short pause before it starts moving
                    start();
                    return true;
                }
            }
            if (dir != 0) {
                if (e.getRepeatCount() == 0 || (held & dir) == 0) {
                    if (held == 0) heldSince = lastKey;
                    held |= dir;
                    step(); // move right away, so a tap moves a little
                    start();
                }
                return true;
            }
            // OK: press where the pointer is. Holding it long-presses.
            if (e.getRepeatCount() == 0 && !touching) {
                touching = true;
                touchDownTime = SystemClock.uptimeMillis();
                touch(MotionEvent.ACTION_DOWN);
                dot.setColor(0xFF4FC3F7);
                dot.invalidateSelf();
            }
            return true;
        }

        private void start() {
            handler.removeCallbacks(this);
            handler.postDelayed(this, FRAME_MS);
        }

        private void scheduleHide() {
            handler.removeCallbacks(hide);
            handler.postDelayed(hide, HIDE_AFTER_MS);
        }

        /** Movement loop while an arrow is held. */
        @Override
        public void run() {
            if (held == 0) return;
            step();
            handler.postDelayed(this, FRAME_MS);
        }

        private void step() {
            long now = SystemClock.uptimeMillis();
            if (now < heldSince) return;
            int w = decor.getWidth(), h = decor.getHeight();
            if (w == 0 || h == 0) return;
            // 4dp per frame at first, up to 20dp after a second of holding.
            float t = Math.min(1f, (now - heldSince) / 1000f);
            float speed = (4 + 16 * t * t) * density;
            float dx = 0, dy = 0;
            if ((held & LEFT) != 0) dx -= speed;
            if ((held & RIGHT) != 0) dx += speed;
            if ((held & UP) != 0) dy -= speed;
            if ((held & DOWN) != 0) dy += speed;
            // Keep the whole dot on screen.
            float m = radius;
            float nx = Math.max(m, Math.min(w - 1 - m, x + dx));
            float ny = Math.max(m, Math.min(h - 1 - m, y + dy));
            // Pushing against an edge scrolls the page that way.
            float vs = 0, hs = 0;
            if (dy < 0 && ny <= m) vs = 1;
            if (dy > 0 && ny >= h - 1 - m) vs = -1;
            if (dx < 0 && nx <= m) hs = -1;
            if (dx > 0 && nx >= w - 1 - m) hs = 1;
            if ((vs != 0 || hs != 0) && now - lastScroll >= SCROLL_EVERY_MS) {
                lastScroll = now;
                scroll(vs, hs);
            }
            if (nx != x || ny != y) {
                x = nx;
                y = ny;
                place();
                if (touching) touch(MotionEvent.ACTION_MOVE);
            }
        }

        private void setVisible(boolean v) {
            try {
                if (v == visible) return;
                visible = v;
                if (v) {
                    if (!addLayer()) {
                        visible = false;
                        return;
                    }
                    if (x < 0 || y < 0) {
                        x = decor.getWidth() / 2f;
                        y = decor.getHeight() / 2f;
                    }
                    layer.getOverlay().add(dot);
                    place();
                } else {
                    if (layer != null) layer.getOverlay().remove(dot);
                    held = 0;
                }
            } catch (Throwable t) {
                Log.e(TAG, "pointer show/hide failed", t);
            }
        }

        private boolean addLayer() {
            if (layerAdded) return true;
            try {
                if (layer == null) layer = new View(activity);
                // A sub-window of the screen's window: same size and place, drawn above it and its
                // page surface. It never takes focus or touches.
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                        PixelFormat.TRANSLUCENT);
                activity.getWindowManager().addView(layer, lp);
                layerAdded = true;
            } catch (Throwable t) {
                Log.e(TAG, "can't add the pointer window", t);
            }
            return layerAdded;
        }

        void dispose() {
            handler.removeCallbacks(this);
            handler.removeCallbacks(hide);
            handler.removeCallbacks(checkEditing);
            try {
                if (layerAdded) activity.getWindowManager().removeView(layer);
            } catch (Throwable t) {
                Log.e(TAG, "can't remove the pointer window", t);
            }
            layerAdded = false;
        }

        private void place() {
            int cx = Math.round(x), cy = Math.round(y);
            dot.setBounds(cx - radius, cy - radius, cx + radius, cy + radius);
            dot.invalidateSelf();
        }

        /** A finger touch at the pointer. */
        private void touch(int action) {
            long now = SystemClock.uptimeMillis();
            MotionEvent.PointerProperties[] props = {new MotionEvent.PointerProperties()};
            props[0].id = 0;
            props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
            MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
            coords[0].x = x;
            coords[0].y = y;
            coords[0].pressure = 1;
            coords[0].size = 1;
            MotionEvent ev = MotionEvent.obtain(touchDownTime, now, action, 1, props, coords,
                    0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
            try {
                decor.dispatchTouchEvent(ev);
            } finally {
                ev.recycle();
            }
        }

        /**
         * A mouse-wheel turn. Sent to the middle of the screen in the scrolling direction, so it
         * lands on the page even while the pointer sits on the toolbar.
         */
        private void scroll(float vs, float hs) {
            long now = SystemClock.uptimeMillis();
            MotionEvent.PointerProperties[] props = {new MotionEvent.PointerProperties()};
            props[0].id = 0;
            props[0].toolType = MotionEvent.TOOL_TYPE_MOUSE;
            MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
            coords[0].x = vs != 0 ? x : decor.getWidth() / 2f;
            coords[0].y = vs != 0 ? decor.getHeight() / 2f : y;
            coords[0].setAxisValue(MotionEvent.AXIS_VSCROLL, vs);
            coords[0].setAxisValue(MotionEvent.AXIS_HSCROLL, hs);
            MotionEvent ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, props, coords,
                    0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
            try {
                decor.dispatchGenericMotionEvent(ev);
            } finally {
                ev.recycle();
            }
        }

        /** A menu or dialog opened over the browser: it gets the keys, so let go of everything. */
        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            if (hasFocus) return;
            held = 0;
            if (touching) {
                touch(MotionEvent.ACTION_CANCEL);
                touching = false;
                dot.setColor(0xF0FFFFFF);
            }
            outline.setSuppressed(false);
            setVisible(false);
        }
    }
}
