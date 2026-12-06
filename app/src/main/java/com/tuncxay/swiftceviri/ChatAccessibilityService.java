package com.tuncxay.swiftceviri;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;

public class ChatAccessibilityService extends AccessibilityService {
    public static ChatAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Faz 2 otomatik sohbet dinleme kancasi icin hazir
    }

    @Override
    public void onInterrupt() {
        instance = null;
    }

    public String findTextAt(int x, int y) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        List<String> matches = new ArrayList<>();
        collectTextAtPoint(root, x, y, matches);
        if (matches.isEmpty()) return null;
        return matches.get(matches.size() - 1);
    }

    private void collectTextAtPoint(AccessibilityNodeInfo node, int x, int y, List<String> out) {
        if (node == null) return;
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (rect.contains(x, y)) {
            if (node.getText() != null && !node.getText().toString().trim().isEmpty()) {
                out.add(node.getText().toString().trim());
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                collectTextAtPoint(node.getChild(i), x, y, out);
            }
        }
    }

    public boolean replaceInputBoxText(int x, int y, String newText) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        AccessibilityNodeInfo editNode = findEditableAtPoint(root, x, y);
        if (editNode == null) editNode = findFocusedEditable(root);
        if (editNode != null) {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText);
            return editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        }
        return false;
    }

    private AccessibilityNodeInfo findEditableAtPoint(AccessibilityNodeInfo node, int x, int y) {
        if (node == null) return null;
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (rect.contains(x, y) && node.isEditable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findEditableAtPoint(node.getChild(i), x, y);
            if (found != null) return found;
        }
        return null;
    }

    private AccessibilityNodeInfo findFocusedEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isEditable() && node.isFocused()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findFocusedEditable(node.getChild(i));
            if (found != null) return found;
        }
        return null;
    }
}
