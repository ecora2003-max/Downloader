package com.ecora.downloader;

/** Direction locking avoids interpreting taps, address editing and diagonal scrolling as gestures. */
final class GesturePolicy {
    static boolean horizontal(float dx, float dy, float slop) {
        return Math.abs(dx) >= slop && Math.abs(dx) > 1.5f * Math.abs(dy);
    }
    static boolean refresh(float dx, float dy, float slop, boolean atTop) {
        return atTop && dy >= slop && dy > 1.5f * Math.abs(dx);
    }
    static boolean commitSwipe(float dx, float width, float minimum) {
        return Math.abs(dx) >= Math.min(width * .27f, minimum);
    }
    static int adjacent(int index, int count, float dx) {
        if (index < 0 || dx == 0) return -1;
        int next = index + (dx > 0 ? -1 : 1);
        return next >= 0 && next < count ? next : -1;
    }
}
