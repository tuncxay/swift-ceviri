package com.tuncxay.swiftceviri;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatAccessibilityService extends AccessibilityService {
    public static ChatAccessibilityService instance;
    private static final Set<String> CHAT_APPS = new HashSet<>(Arrays.asList(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.instagram.android"
    ));
    private String lastAutoTranslated = "";

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        String pkg = event.getPackageName().toString();
        if (!CHAT_APPS.contains(pkg)) return;

        FloatingBubbleService bubble = FloatingBubbleService.instance;
        if (bubble == null) return;

        String contact = detectActiveContactName();
        if (contact != null && ContactLangStore.isAutoMode(this, contact)) {
            String latestMsg = findLatestChatMessage();
            if (latestMsg != null && !latestMsg.equals(lastAutoTranslated) && latestMsg.length() > 1) {
                lastAutoTranslated = latestMsg;
                bubble.triggerAutoChatTranslate(contact, latestMsg);
            }
        }
    }

    @Override
    public void onInterrupt() { instance = null; }

    public String detectActiveContactName() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        List<String> topTexts = new ArrayList<>();
        collectTopHeaderTexts(root, topTexts);
        for (String t : topTexts) {
            if (!t.equalsIgnoreCase("WhatsApp") && !t.equalsIgnoreCase("Telegram")
                    && !t.equalsIgnoreCase("Instagram") && !t.contains(":")) {
                return t;
            }
        }
        return null;
    }

    private void collectTopHeaderTexts(AccessibilityNodeInfo node, List<String> out) {
        if (node == null) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.top >= 0 && r.bottom < 320 && node.getText() != null) {
            String s = node.getText().toString().trim();
            if (!s.isEmpty()) out.add(s);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectTopHeaderTexts(node.getChild(i), out);
        }
    }

    public String findLatestChatMessage() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        List<String> messages = new ArrayList<>();
        collectVisibleMessages(root, messages);
        return messages.isEmpty() ? null : messages.get(messages.size() - 1);
    }

    private void collectVisibleMessages(AccessibilityNodeInfo node, List<String> out) {
        if (node == null) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.top > 300 && r.bottom < 1900 && !node.isEditable() && node.getText() != null) {
            String s = node.getText().toString().trim();
            if (s.length() > 1 && !s.matches("^\\d{1,2}:\\d{2}$")) {
                out.add(s);
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectVisibleMessages(node.getChild(i), out);
        }
    }

    public String findTextAt(int x, int y) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        List<String> matches = new ArrayList<>();
        collectTextAtPoint(root, x, y, matches);
        return matches.isEmpty() ? null : matches.get(matches.size() - 1);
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
