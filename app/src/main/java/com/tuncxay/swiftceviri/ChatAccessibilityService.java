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

    public static class TextNodeHit {
        public final String text;
        public final Rect bounds;
        public TextNodeHit(String text, Rect bounds) {
            this.text = text;
            this.bounds = bounds;
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        String pkg = event.getPackageName().toString();
        FloatingBubbleService bubble = FloatingBubbleService.instance;
        if (bubble == null) return;

        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            bubble.clearInlineOverlays();
        }

        if (!CHAT_APPS.contains(pkg)) return;

        String contact = detectActiveContactName();
        if (contact != null && ContactLangStore.isAutoMode(this, contact)) {
            List<TextNodeHit> hits = findVisibleMessageNodes();
            if (!hits.isEmpty()) {
                bubble.translateVisibleMessagesInline(contact, hits);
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

    public List<TextNodeHit> findVisibleMessageNodes() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        List<TextNodeHit> out = new ArrayList<>();
        if (root == null) return out;
        collectVisibleMessageNodes(root, out);
        return out;
    }

    private void collectVisibleMessageNodes(AccessibilityNodeInfo node, List<TextNodeHit> out) {
        if (node == null) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.top > 240 && r.bottom < 2050 && !node.isEditable()) {
            String s = extractNodeLabel(node);
            if (s != null && s.length() > 1 && !s.matches("^\\d{1,2}:\\d{2}$")) {
                out.add(new TextNodeHit(s, r));
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectVisibleMessageNodes(node.getChild(i), out);
        }
    }

    // TikTok, Instagram yorumları, web siteleri ve uygulama menülerindeki her tür yazıyı yakalar
    public TextNodeHit findHitAt(int x, int y) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        List<TextNodeHit> matches = new ArrayList<>();
        collectHitsAtPoint(root, x, y, matches);
        if (matches.isEmpty()) return null;
        // En içteki (en spesifik) düğümü seç
        return matches.get(matches.size() - 1);
    }

    private void collectHitsAtPoint(AccessibilityNodeInfo node, int x, int y, List<TextNodeHit> out) {
        if (node == null) return;
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (rect.contains(x, y)) {
            String label = extractNodeLabel(node);
            if (label != null && !label.isEmpty()) {
                out.add(new TextNodeHit(label, rect));
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                collectHitsAtPoint(node.getChild(i), x, y, out);
            }
        }
    }

    private String extractNodeLabel(AccessibilityNodeInfo node) {
        if (node.getText() != null && !node.getText().toString().trim().isEmpty()) {
            return node.getText().toString().trim();
        }
        if (node.getContentDescription() != null && !node.getContentDescription().toString().trim().isEmpty()) {
            return node.getContentDescription().toString().trim();
        }
        return null;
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
