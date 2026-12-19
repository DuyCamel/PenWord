package com.duycamel.penword.inkprobe;

import android.app.UiAutomation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.function.Predicate;

/** Optional, after InkProbe has recognized only the synthetic A02 strokes. */
final class ReviewProbe {
    private final UiAutomation ui;

    ReviewProbe(UiAutomation ui) {
        this.ui = ui;
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo node, Predicate<AccessibilityNodeInfo> match) {
        if (node == null) return null;
        if (match.test(node)) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo result = find(node.getChild(i), match);
            if (result != null) return result;
        }
        return null;
    }

    private AccessibilityNodeInfo await(String step, Predicate<AccessibilityNodeInfo> match) {
        for (int i = 0; i < 40; i++) {
            SystemClock.sleep(150);
            AccessibilityNodeInfo root = ui.getRootInActiveWindow();
            if (root == null || !"com.duycamel.penword".equals(root.getPackageName())) continue;
            AccessibilityNodeInfo result = find(root, match);
            if (result != null) return result;
        }
        throw new IllegalStateException("I02 timeout: " + step);
    }

    private static String text(AccessibilityNodeInfo node) {
        return node.getText() == null ? "" : node.getText().toString().replaceAll("\\s+", " ");
    }

    private void tap(String label) {
        AccessibilityNodeInfo button = await(label, n -> n.isEnabled() && n.isClickable()
                && !n.isEditable() && label.equalsIgnoreCase(text(n)));
        if (!button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            throw new IllegalStateException("I02 click: " + label);
    }

    private void replace(String value) {
        AccessibilityNodeInfo field = await("field", n -> n.isEditable() && n.isEnabled());
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
            throw new IllegalStateException("I02 edit");
        await("updated field", n -> n.isEditable() && value.equals(text(n)));
    }

    private void history(String expected, boolean erased) {
        String status = erased ? "Đã xóa đề xuất đo của dòng." : "Đã lưu trên máy.";
        await("save", n -> status.equals(text(n)));
        await("lesson", n -> n.isEditable() && expected.equals(text(n)));
        AccessibilityNodeInfo heading = await("heading", n -> n.isClickable() && text(n).startsWith("☰ A02 · "));
        if (!heading.performAction(AccessibilityNodeInfo.ACTION_CLICK)) throw new IllegalStateException("I02 menu");
        tap("Xem nét và sửa dòng tại con trỏ");
        await("line", n -> "Dòng 1".equals(text(n)));
        await("preserved ink", n -> "Vùng nét viết".equals(n.getContentDescription()));
        await("approved", n -> "Bản đã duyệt A02 QA".equals(text(n)));
        await("line text", n -> n.isEditable() && expected.equals(text(n)));
    }

    void verify(String candidate) {
        String measurement = "Đề xuất khi đo " + candidate.replaceAll("\\s+", " ");
        AccessibilityNodeInfo optIn = await("consent", n -> n.isCheckable() &&
                text(n).startsWith("Đo thử dòng này."));
        if (optIn.isChecked() || !optIn.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            throw new IllegalStateException("I02 expected unchecked consent");
        await("checked", n -> n.isCheckable() && n.isChecked());
        replace("A02 QA");
        tap("Chốt dòng");
        history("A02 QA", false);
        await("original suggestion", n -> measurement.equals(text(n)));
        replace("A02 đã sửa");
        tap("Lưu");
        history("A02 đã sửa", false);
        await("preserved suggestion", n -> measurement.equals(text(n)));
        tap("Xóa đề xuất đo");
        await("erase confirmation", n -> "Xóa đề xuất đo của dòng 1?".equals(text(n)));
        tap("Xóa đề xuất");
        history("A02 đã sửa", true);
        if (find(ui.getRootInActiveWindow(), n -> measurement.equals(text(n)) ||
                "Xóa đề xuất đo".equalsIgnoreCase(text(n))) != null)
            throw new IllegalStateException("I02 suggestion still present");
        tap("Hủy");
    }
}
