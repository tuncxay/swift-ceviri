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
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.instagram.android",
            "org.telegram.messenger",
            "com.facebook.orca",
            "com.discord",
            "com.snapchat.android"
    ));

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Olay tabanlı hafif izleme (şifre alanlarını kesinlikle yoksay)
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
    }

    public static class NodeMatch {
        public final String text;
        public final AccessibilityNodeInfo editableNode;
        public final Rect bounds;

        public NodeMatch(String text, AccessibilityNodeInfo editableNode, Rect bounds) {
            this.text = text;
            this.editableNode = editableNode;
            this.bounds = bounds;
        }
    }

    /**
     * Büyüteç baloncuğunun bırakıldığı (x, y) koordinatındaki en küçük metin düğümünü bulur.
     */
    public NodeMatch findNodeAt(int x, int y) {
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        try {
            if (getWindows() != null) {
                for (android.view.accessibility.AccessibilityWindowInfo win : getWindows()) {
                    if (win.getRoot() != null) {
                        roots.add(win.getRoot());
                    }
                }
            }
        } catch (Exception ignored) {}

        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null && !roots.contains(activeRoot)) {
            roots.add(activeRoot);
        }

        NodeMatch bestMatch = null;
        long bestArea = Long.MAX_VALUE;

        for (AccessibilityNodeInfo root : roots) {
            if (root == null) continue;
            CharSequence pkg = root.getPackageName();
            if (pkg != null && pkg.toString().equals(getPackageName())) continue;

            NodeMatch candidate = searchSmallestNode(root, x, y, bestArea);
            if (candidate != null) {
                long area = (long) candidate.bounds.width() * candidate.bounds.height();
                if (area > 0 && area < bestArea) {
                    bestArea = area;
                    bestMatch = candidate;
                }
            }
        }
        return bestMatch;
    }

    private NodeMatch searchSmallestNode(AccessibilityNodeInfo node, int x, int y, long currentBestArea) {
        if (node == null || node.isPassword()) return null;

        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (!bounds.contains(x, y)) return null;

        NodeMatch best = null;
        long bestArea = currentBestArea;

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            NodeMatch childMatch = searchSmallestNode(child, x, y, bestArea);
            if (childMatch != null) {
                long area = (long) childMatch.bounds.width() * childMatch.bounds.height();
                if (area > 0 && area < bestArea) {
                    bestArea = area;
                    best = childMatch;
                }
            }
        }

        if (best != null) return best;

        CharSequence text = node.getText();
        if (text == null || text.toString().trim().isEmpty()) {
            text = node.getContentDescription();
        }

        if (text != null && !text.toString().trim().isEmpty()) {
            long area = (long) bounds.width() * bounds.height();
            if (area > 0 && area < bestArea) {
                return new NodeMatch(
                        text.toString().trim(),
                        node.isEditable() ? node : null,
                        bounds
                );
            }
        }
        return null;
    }

    public boolean replaceInputText(AccessibilityNodeInfo node, String translatedText) {
        if (node == null || !node.isEditable() || node.isPassword()) return false;
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, translatedText);
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
    }
}
