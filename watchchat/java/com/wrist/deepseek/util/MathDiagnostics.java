package com.wrist.deepseek.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent counters for LaTeX commands MathText did not understand. */
public final class MathDiagnostics {
    private static final String PREFS = "latex_diagnostics";
    private static final String KEY = "commands";
    private static final Object LOCK = new Object();

    private MathDiagnostics() {
    }

    public static void record(Context c, Iterable<String> commands) {
        if (c == null || commands == null) return;
        synchronized (LOCK) {
            Map<String, Integer> map = read(c);
            boolean changed = false;
            for (String command : commands) {
                if (command == null || command.isEmpty()) continue;
                Integer old = map.get(command);
                map.put(command, old == null ? 1 : old + 1);
                changed = true;
            }
            if (changed) write(c, map);
        }
    }

    public static Map<String, Integer> snapshot(Context c) {
        synchronized (LOCK) {
            Map<String, Integer> map = read(c);
            List<Map.Entry<String, Integer>> list = new ArrayList<>(map.entrySet());
            Collections.sort(list, new Comparator<Map.Entry<String, Integer>>() {
                @Override
                public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                    int byCount = b.getValue().compareTo(a.getValue());
                    return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
                }
            });
            Map<String, Integer> sorted = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : list) sorted.put(e.getKey(), e.getValue());
            return sorted;
        }
    }

    public static int count(Context c) {
        synchronized (LOCK) {
            return read(c).size();
        }
    }

    public static void clear(Context c) {
        if (c == null) return;
        synchronized (LOCK) {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
        }
    }

    private static Map<String, Integer> read(Context c) {
        Map<String, Integer> map = new LinkedHashMap<>();
        String raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return map;
        for (String line : raw.split("\n")) {
            int tab = line.lastIndexOf('\t');
            if (tab <= 0) continue;
            try {
                map.put(line.substring(0, tab), Integer.parseInt(line.substring(tab + 1)));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    private static void write(Context c, Map<String, Integer> map) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (b.length() > 0) b.append('\n');
            b.append(e.getKey()).append('\t').append(e.getValue());
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, b.toString()).apply();
    }
}
