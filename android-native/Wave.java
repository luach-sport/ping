package com.luachsport.ping;

import java.util.List;

/** How loud a sound is along the way: 40 digits (0-9), drawn as bars on the screen. Plain Java. */
final class Wave {
    private Wave() { }

    static final int BARS = 40;

    /** levels: how loud, one number for each little while, from the start to the end. */
    static String of(List<Integer> levels) {
        if (levels == null || levels.isEmpty()) return "";
        int n = levels.size(), top = 1;
        int[] bars = new int[BARS];
        for (int i = 0; i < BARS; i++) {
            int from = i * n / BARS, to = Math.max(from + 1, (i + 1) * n / BARS);
            for (int j = from; j < to && j < n; j++) bars[i] = Math.max(bars[i], Math.abs(levels.get(j)));
            top = Math.max(top, bars[i]);
        }
        StringBuilder s = new StringBuilder();
        for (int b : bars) s.append((char) ('0' + (int) Math.min(9, Math.round(9 * Math.sqrt((double) b / top)))));
        return s.toString();
    }
}
