package com.autotunemobile.app;

import java.util.Locale;

/** Time, gain and zoom calculations, independent of screen density. */
final class StudioScale {
    static final float[] WINDOWS = {1.5f, 3f, 6f, 12f, 24f, 48f, 96f, 192f, 384f, 768f};
    static final int DEFAULT = 3;

    static String clock(float seconds) {
        int cs = Math.max(0, Math.round(seconds * 100));
        return String.format(Locale.ROOT, "%02d:%02d.%02d", cs / 6000, cs / 100 % 60, cs % 100);
    }

    static float anchor(float start, float oldWindow, float window, float time, float limit) {
        float fraction = (time - start) / oldWindow;
        if (fraction < 0 || fraction > 1) fraction = .32f;
        return Math.max(0, Math.min(Math.max(0, limit - window), time - fraction * window));
    }

    static float tick(float span, float widthDp) {
        float min = span * 44 / Math.max(1, widthDp);
        float units = (float) Math.pow(10, Math.floor(Math.log10(min)));
        return units * (min <= units ? 1 : min <= 2 * units ? 2 : min <= 5 * units ? 5 : 10);
    }

    static float meter(float peak) {
        if (!Float.isFinite(peak) || peak <= .001f) return 0;
        return Math.min(1f, 1f + (float) Math.log10(peak) / 3);
    }

    static int drag(int from, int max, float deltaDp) {
        return Math.max(0, Math.min(max, from + Math.round(deltaDp * max / 150f)));
    }
}
