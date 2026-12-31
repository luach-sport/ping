package com.luachsport.ping;

import org.json.JSONObject;

/** How a status's text looks: only a few small numbers, so it weighs nothing. Checked, since it comes from other phones. */
final class Style {
    private Style() { }

    /** c = colour (0-9), m = colour behind the words (0 = none, 1-9), z = size (0-4, 2 = usual), h = side (0 middle, 1 right, 2 left), v = place (0 middle, 1 top, 2 bottom), b = bold (0/1). */
    private static final String[] KEYS = { "c", "m", "z", "h", "v", "b" };
    private static final int[] MAX = { 9, 9, 4, 2, 2, 1 };

    static JSONObject clean(JSONObject s) throws Exception {
        if (s == null) return null;
        JSONObject o = new JSONObject();
        for (int i = 0; i < KEYS.length; i++) if (s.has(KEYS[i])) o.put(KEYS[i], Math.max(0, Math.min(MAX[i], s.optInt(KEYS[i]))));
        return o.length() == 0 ? null : o;
    }
}
