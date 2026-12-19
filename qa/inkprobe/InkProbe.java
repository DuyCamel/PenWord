package com.duycamel.penword.inkprobe;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.TextView;
import java.util.List;

/** A02. Use a dedicated AVD and a fresh, empty A02 lesson. */
public final class InkProbe extends Instrumentation {
    private static final String APP = "com.duycamel.penword";
    private static final String READY = "Đã sẵn sàng nhận dạng tiếng Việt ngoại tuyến.";
    private static final String REVIEW = "Duyệt dòng nhận dạng";
    private boolean review;
    // Synthetic pen paths in a 270 x 90 box. Each row starts a separate contact.
    private static final int[][] PATHS = {
        {7,18, 36,18}, {22,18, 21,60},
        {48,35, 43,34, 38,36, 34,41, 33,48, 35,55, 39,59, 45,60, 51,58, 55,53,
            56,47, 55,41, 52,36, 48,35},
        {37,28, 45,21, 53,28},
        {65,35, 65,59}, {65,24},
        {114,39, 110,35, 103,34, 97,37, 93,43, 92,51, 95,57, 99,60, 105,60, 111,56, 114,51},
        {115,17, 114,59}, {105,26, 124,26},
        {132,35, 132,60}, {132,24},
        {163,17, 162,60, 163,46, 168,38, 174,35, 180,36, 184,41, 184,60},
        {206,35, 200,34, 195,37, 192,43, 192,51, 195,57, 201,60, 207,59, 212,54,
            214,47, 213,41, 210,37, 206,35},
        {203,70},
        {243,39, 239,35, 232,34, 226,37, 222,43, 222,51, 225,57, 231,60, 238,59, 243,55}
    };

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        review = args != null && "yes".equals(args.getString("verifyReview"));
        start();
    }

    private boolean offline() {
        return Settings.Global.getInt(getTargetContext().getContentResolver(),
                Settings.Global.AIRPLANE_MODE_ON, 0) == 1 &&
            Settings.Global.getInt(getTargetContext().getContentResolver(),
                Settings.Global.WIFI_ON, 1) == 0;
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if (!(Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish")) || !offline())
                throw new IllegalStateException("offline AVD required");
            Activity activity = startActivitySync(new Intent().setClassName(APP, APP + ".MainActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Rect pad = new Rect();
            Rect confirm = new Rect();
            for (int i = 0; i < 60 && pad.isEmpty(); i++) {
                SystemClock.sleep(250);
                runOnMainSync(() -> {
                    View view = activity.getWindow().getDecorView();
                    if (find(view, READY) == null) return;
                    View ink = find(view, "Vùng nét viết");
                    View button = find(view, "Chốt dòng");
                    if (find(view, "☰ A02 · ") == null || !emptyEditor(view) ||
                            ink == null || button == null || !emptyPad(ink)) return;
                    button.getGlobalVisibleRect(confirm);
                    ink.getGlobalVisibleRect(pad);
                });
            }
            if (pad.isEmpty() || confirm.isEmpty())
                throw new IllegalStateException("empty A02 lesson and local language model required");
            float scale = Math.min(pad.width() / 270f, pad.height() / 90f);
            for (int[] path : PATHS) {
                if (!activity.hasWindowFocus() || !offline()) throw new IllegalStateException("focus or network changed");
                stroke(path, scale, pad.centerX() - 130 * scale, pad.centerY() - 44 * scale);
            }
            if (!activity.hasWindowFocus() || !offline()) throw new IllegalStateException("focus or network changed");
            stroke(new int[]{confirm.centerX(), confirm.centerY()}, 1, 0, 0);
            for (int i = 0; i < 65; i++) {
                SystemClock.sleep(500);
                AccessibilityNodeInfo root = getUiAutomation().getRootInActiveWindow();
                if (root == null || !APP.equals(root.getPackageName()) ||
                        root.findAccessibilityNodeInfosByText(REVIEW).stream().noneMatch(
                            node -> !node.isEditable() && android.text.TextUtils.equals(REVIEW, node.getText()))) continue;
                String candidate = firstEditable(root);
                if (candidate == null || candidate.trim().isEmpty()) continue;
                if (!offline()) throw new IllegalStateException("network changed");
                result.putString("candidate", candidate);
                result.putInt("strokes", PATHS.length);
                if (review) {
                    new ReviewProbe(getUiAutomation()).verify(candidate);
                    result.putString("review", "opt_in_edit_erase_ok");
                }
                finish(Activity.RESULT_OK, result);
                return;
            }
            throw new IllegalStateException("no recognition dialog");
        } catch (Exception ex) {
            result.putString("failure", ex instanceof IllegalStateException ? ex.getMessage() : ex.getClass().getName());
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private static boolean emptyPad(View view) {
        try {
            return ((List<?>) view.getClass().getMethod("getLines").invoke(view)).isEmpty();
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static View find(View view, String label) {
        if (label.equals(view.getContentDescription())) return view;
        if (view instanceof TextView && !(view instanceof EditText)) {
            String text = ((TextView) view).getText().toString().replaceAll("\\s+", " ");
            if (text.equals(label) || label.startsWith("☰") && text.startsWith(label)) return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), label);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static boolean emptyEditor(View view) {
        if (view instanceof EditText) return ((EditText) view).length() == 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (emptyEditor(group.getChildAt(i))) return true;
        }
        return false;
    }

    private static String firstEditable(AccessibilityNodeInfo node) {
        if (node.isEditable() && node.getText() != null) return node.getText().toString();
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            String text = firstEditable(child);
            if (text != null) return text;
        }
        return null;
    }

    private void stroke(int[] points, float scale, float left, float top) {
        long start = SystemClock.uptimeMillis();
        event(start, MotionEvent.ACTION_DOWN, left + points[0] * scale, top + points[1] * scale);
        for (int i = 2; i < points.length; i += 2) {
            int dx = points[i] - points[i - 2], dy = points[i + 1] - points[i - 1];
            int steps = (int) Math.ceil(Math.hypot(dx, dy) / 3);
            for (int k = 1; k <= steps; k++) {
                SystemClock.sleep(10);
                event(start, MotionEvent.ACTION_MOVE,
                    left + (points[i - 2] + dx * k / (float) steps) * scale,
                    top + (points[i - 1] + dy * k / (float) steps) * scale);
            }
        }
        SystemClock.sleep(18);
        event(start, MotionEvent.ACTION_UP,
              left + points[points.length - 2] * scale, top + points[points.length - 1] * scale);
        SystemClock.sleep(70);
    }

    private void event(long start, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            sendPointerSync(event);
        } finally {
            event.recycle();
        }
    }
}
