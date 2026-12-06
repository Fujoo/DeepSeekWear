package com.wrist.deepseek.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts common LaTeX math into readable Unicode for the watch's TextViews.
 * It deliberately stays lightweight: no WebView, no bundled TeX engine.
 */
public final class MathText {
    /** Private-use marker tells Markdown to center and tint a display formula. */
    public static final char BLOCK = '\uE000';
    public static final char FRAC_START = '\uE001';
    public static final char FRAC_SEP = '\uE002';
    public static final char FRAC_END = '\uE003';
    public static final char SQRT_START = '\uE004';
    public static final char SQRT_END = '\uE005';

    private static final Map<String, String> SYMBOLS = new HashMap<>();
    private static final Set<String> UNKNOWN = new LinkedHashSet<>();

    static {
        String[][] pairs = {
                {"cap", "∩"}, {"cup", "∪"}, {"mid", "|"}, {"cdot", "·"},
                {"times", "×"}, {"div", "÷"}, {"pm", "±"}, {"mp", "∓"},
                {"le", "≤"}, {"leq", "≤"}, {"ge", "≥"}, {"geq", "≥"},
                {"ne", "≠"}, {"neq", "≠"}, {"approx", "≈"}, {"equiv", "≡"},
                {"infty", "∞"}, {"pi", "π"}, {"theta", "θ"}, {"alpha", "α"},
                {"beta", "β"}, {"gamma", "γ"}, {"delta", "δ"}, {"lambda", "λ"},
                {"mu", "μ"}, {"sigma", "σ"}, {"phi", "φ"}, {"omega", "ω"},
                {"sum", "Σ"}, {"prod", "∏"}, {"int", "∫"}, {"partial", "∂"},
                {"nabla", "∇"}, {"forall", "∀"}, {"exists", "∃"}, {"in", "∈"},
                {"notin", "∉"}, {"subset", "⊂"}, {"subseteq", "⊆"},
                {"supset", "⊃"}, {"to", "→"}, {"rightarrow", "→"},
                {"leftarrow", "←"}, {"leftrightarrow", "↔"}, {"therefore", "∴"},
                {"because", "∵"}, {"ldots", "…"}, {"cdots", "⋯"}, {"dots", "…"},
                {"%", "%"}, {"$", "$"}, {"&", "&"}, {"#", "#"}, {"_", "_"},
                {"{", "{"}, {"}", "}"}, {" ", " "}, {",", " "}, {";", " "},
                {"!", ""}, {":", " "}
        };
        for (String[] p : pairs) SYMBOLS.put(p[0], p[1]);

        String[][] extra = {
                {"triangle", "△"}, {"square", "□"}, {"angle", "∠"},
                {"perp", "⊥"}, {"parallel", "∥"}, {"nparallel", "∦"},
                {"downarrow", "↓"}, {"uparrow", "↑"}, {"updownarrow", "↕"},
                {"nearrow", "↗"}, {"searrow", "↘"}, {"swarrow", "↙"},
                {"nwarrow", "↖"}, {"longrightarrow", "⟶"}, {"longleftarrow", "⟵"},
                {"Longrightarrow", "⟹"}, {"Longleftarrow", "⟸"},
                {"Leftrightarrow", "⇔"}, {"Rightarrow", "⇒"}, {"Leftarrow", "⇐"},
                {"rightleftharpoons", "⇌"}, {"leftharpoons", "⇋"},
                {"leftharpoonup", "↼"}, {"rightharpoondown", "⇁"},
                {"mapsto", "↦"}, {"longmapsto", "⟼"},
                {"leqslant", "≤"}, {"geqslant", "≥"}, {"ll", "≪"}, {"gg", "≫"},
                {"sim", "∼"}, {"simeq", "≃"}, {"cong", "≅"}, {"propto", "∝"},
                {"ni", "∋"}, {"notni", "∌"}, {"nexists", "∄"},
                {"emptyset", "∅"}, {"varnothing", "∅"},
                {"epsilon", "ε"}, {"varepsilon", "ε"}, {"zeta", "ζ"}, {"eta", "η"},
                {"iota", "ι"}, {"kappa", "κ"}, {"nu", "ν"}, {"xi", "ξ"},
                {"omicron", "ο"}, {"rho", "ρ"}, {"varrho", "ϱ"}, {"varsigma", "ς"},
                {"tau", "τ"}, {"upsilon", "υ"}, {"chi", "χ"}, {"psi", "ψ"},
                {"Gamma", "Γ"}, {"Delta", "Δ"}, {"Theta", "Θ"}, {"Lambda", "Λ"},
                {"Xi", "Ξ"}, {"Pi", "Π"}, {"Sigma", "Σ"}, {"Upsilon", "Υ"},
                {"Phi", "Φ"}, {"Psi", "Ψ"}, {"Omega", "Ω"},
                {"circ", "∘"}, {"degree", "°"}, {"surd", "√"},
                {"vert", "|"}, {"Vert", "‖"}, {"lvert", "|"}, {"rvert", "|"},
                {"lVert", "‖"}, {"rVert", "‖"}, {"backslash", "\\"},
                {"hookrightarrow", "↪"}, {"hookleftarrow", "↩"},
                {"rightrightarrows", "⇉"}, {"leftleftarrows", "⇇"},
                {"doteq", "≐"}, {"asymp", "≍"}, {"bowtie", "⋈"},
                {"models", "⊨"}, {"vdash", "⊢"}, {"dashv", "⊣"},
                {"smile", "⌣"}, {"frown", "⌢"}, {"star", "⋆"}, {"ast", "∗"},
                {"oplus", "⊕"}, {"ominus", "⊖"}, {"otimes", "⊗"}, {"oslash", "⊘"},
                {"sin", "sin"}, {"cos", "cos"}, {"tan", "tan"}, {"cot", "cot"},
                {"sec", "sec"}, {"csc", "csc"}, {"arcsin", "arcsin"},
                {"arccos", "arccos"}, {"arctan", "arctan"}, {"sinh", "sinh"},
                {"cosh", "cosh"}, {"tanh", "tanh"}, {"log", "log"}, {"ln", "ln"},
                {"lg", "lg"}, {"lim", "lim"}, {"max", "max"}, {"min", "min"},
                {"sup", "sup"}, {"inf", "inf"}, {"det", "det"}, {"gcd", "gcd"},
                {"mod", "mod"}, {"bmod", "mod"}, {"pmod", "mod"},
                {"setminus", "∖"}, {"smallsetminus", "∖"}, {"complement", "∁"},
                {"lfloor", "⌊"}, {"rfloor", "⌋"}, {"lceil", "⌈"}, {"rceil", "⌉"},
                {"langle", "⟨"}, {"rangle", "⟩"}, {"lbrace", "{"}, {"rbrace", "}"},
                {"lt", "<"}, {"gt", ">"}, {"colon", ":"}, {"oint", "∮"},
                {"iint", "∬"}, {"iiint", "∭"}, {"oiint", "∯"},
                {"nleq", "≰"}, {"ngeq", "≱"}, {"nsubseteq", "⊈"}, {"subsetneq", "⊊"},
                {"supseteq", "⊇"}, {"supsetneq", "⊋"},
        };
        for (String[] p : extra) SYMBOLS.put(p[0], p[1]);
    }

    private MathText() {
    }

    /** Format LaTeX math outside fenced code blocks. */
    public static String formatMarkdown(String md) {
        if (md == null || md.isEmpty()) return md == null ? "" : md;
        String[] lines = md.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder out = new StringBuilder(md.length() + 32);
        StringBuilder plain = new StringBuilder();
        boolean code = false;
        for (String line : lines) {
            if (line.trim().startsWith("```")) {
                if (!code) {
                    out.append(formatSegment(plain.toString()));
                    plain.setLength(0);
                }
                out.append(line).append('\n');
                code = !code;
                continue;
            }
            if (code) {
                out.append(line).append('\n');
            } else {
                if (looksLikePlainMath(line)) line = normalizePlainMath(line);
                plain.append(line).append('\n');
            }
        }
        if (!code) out.append(formatSegment(plain.toString()));
        return out.toString();
    }

    private static boolean looksLikePlainMath(String line) {
        if (line == null || line.isEmpty()) return false;
        if (line.matches(".*[\\u4e00-\\u9fff].*")) return false;
        if (!line.matches(".*[=+*/^-].*")) return false;
        return line.matches(".*(sin|cos|tan|pi|sqrt|triangle|π|frac).*");
    }

    private static String formatSegment(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            int open = s.indexOf("\\[", i);
            int inline = s.indexOf("\\(", i);
            int next;
            boolean block;
            if (open < 0 && inline < 0) {
                out.append(s.substring(i));
                break;
            }
            if (open >= 0 && (inline < 0 || open < inline)) {
                next = open;
                block = true;
            } else {
                next = inline;
                block = false;
            }
            out.append(s, i, next);
            String close = block ? "\\]" : "\\)";
            int end = s.indexOf(close, next + 2);
            if (end < 0) {
                // Half-streamed formula: leave the rest for the next frame.
                out.append(s.substring(next));
                break;
            }
            String expr = slashFractions(formatExpr(s.substring(next + 2, end)));
            if (block) {
                // Normalize to exactly one blank line around a display formula.
                while (out.length() > 0 && out.charAt(out.length() - 1) == '\n') {
                    out.deleteCharAt(out.length() - 1);
                }
                if (out.length() > 0) out.append("\n\n");
                for (String line : expr.split("\n", -1)) {
                    if (!line.isEmpty()) {
                        out.append(BLOCK).append(line).append('\n');
                    }
                }
                out.append('\n');
                // Absorb source blank lines after a display formula too.
                int after = end + 2;
                while (after < s.length() && Character.isWhitespace(s.charAt(after))) after++;
                i = after;
                continue;
            } else {
                out.append(expr);
            }
            i = end + 2;
        }
        String result = out.toString();
        if (result.contains("/pi") || result.contains("pi/")) {
            result = normalizePlainMath(result);
        }
        return result;
    }

    /** Recursive formatter for a single LaTeX expression. */
    public static String formatExpr(String s) {
        s = normalizePlainMath(s);
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length() && s.charAt(i + 1) == '\\') {
                out.append('\n');
                i += 2;
                continue;
            }
            if (ch == '\\') {
                if (i + 1 >= s.length()) break;
                char n = s.charAt(i + 1);
                if (!Character.isLetter(n)) {
                    String sym = SYMBOLS.get(String.valueOf(n));
                    out.append(sym == null ? String.valueOf(n) : sym);
                    i += 2;
                    continue;
                }
                int start = i + 1;
                int j = start;
                while (j < s.length() && Character.isLetter(s.charAt(j))) j++;
                String cmd = s.substring(start, j);
                int[] pos = {j};
                if ("frac".equals(cmd) || "dfrac".equals(cmd) || "tfrac".equals(cmd)) {
                    String a = formatExpr(groupToken(s, pos));
                    String b = formatExpr(groupToken(s, pos));
                    if (a.indexOf(SQRT_START) >= 0 || b.indexOf(SQRT_START) >= 0) {
                        // Keep the radical span alive inside a linear division;
                        // a ReplacementSpan cannot host another ReplacementSpan.
                        out.append(flattenFractions(a)).append('/').append(flattenFractions(b));
                    } else {
                        out.append(FRAC_START).append(flattenSqrt(flattenFractions(a)))
                                .append(FRAC_SEP).append(flattenSqrt(flattenFractions(b)))
                                .append(FRAC_END);
                    }
                } else if ("binom".equals(cmd)) {
                    String a = groupToken(s, pos);
                    String b = groupToken(s, pos);
                    out.append("C(").append(formatExpr(a)).append(",")
                            .append(formatExpr(b)).append(')');
                } else if ("sqrt".equals(cmd)) {
                    skipSpace(s, pos);
                    String index = "";
                    if (pos[0] < s.length() && s.charAt(pos[0]) == '[') {
                        int close = s.indexOf(']', pos[0] + 1);
                        if (close > pos[0]) {
                            index = s.substring(pos[0] + 1, close);
                            pos[0] = close + 1;
                        }
                    }
                    String a = flattenFractions(flattenSqrt(formatExpr(group(s, pos))));
                    if ("3".equals(index.trim())) {
                        out.append("∛(").append(a).append(')');
                    } else if (!index.trim().isEmpty()) {
                        out.append("√[").append(index.trim()).append("](").append(a).append(')');
                    } else {
                        out.append(SQRT_START).append(a).append(SQRT_END);
                    }
                } else if ("overline".equals(cmd) || "underline".equals(cmd)) {
                    String a = formatExpr(group(s, pos));
                    char mark = "overline".equals(cmd) ? '\u0305' : '\u0332';
                    out.append(decorate(a, mark));
                } else if ("vec".equals(cmd) || "overrightarrow".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u20D7'));
                } else if ("hat".equals(cmd) || "widehat".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u0302'));
                } else if ("bar".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u0304'));
                } else if ("dot".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u0307'));
                } else if ("ddot".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u0308'));
                } else if ("tilde".equals(cmd) || "widetilde".equals(cmd)) {
                    out.append(decorate(formatExpr(group(s, pos)), '\u0303'));
                } else if ("text".equals(cmd) || "mathrm".equals(cmd)
                        || "mathbf".equals(cmd) || "mathit".equals(cmd)
                        || "mathsf".equals(cmd) || "mathtt".equals(cmd)
                        || "mathbb".equals(cmd) || "mathcal".equals(cmd)
                        || "mathfrak".equals(cmd) || "operatorname".equals(cmd)
                        || "ce".equals(cmd) || "pu".equals(cmd)) {
                    if ("operatorname".equals(cmd) && pos[0] < s.length()
                            && s.charAt(pos[0]) == '*') pos[0]++;
                    out.append(formatExpr(group(s, pos)));
                } else if ("textcolor".equals(cmd)) {
                    group(s, pos);
                    out.append(formatExpr(group(s, pos)));
                } else if ("color".equals(cmd)) {
                    group(s, pos);
                    out.append(formatExpr(group(s, pos)));
                } else if ("xrightarrow".equals(cmd) || "xleftarrow".equals(cmd)) {
                    String label = formatExpr(group(s, pos));
                    out.append("xrightarrow".equals(cmd) ? "→" : "←");
                    if (!label.trim().isEmpty()) out.append(' ').append(label);
                } else if ("overset".equals(cmd) || "underset".equals(cmd)
                        || "stackrel".equals(cmd)) {
                    group(s, pos);
                    out.append(formatExpr(group(s, pos)));
                } else if ("tag".equals(cmd) || "label".equals(cmd)
                        || "ref".equals(cmd) || "eqref".equals(cmd)) {
                    group(s, pos);
                } else if ("hspace".equals(cmd) || "vspace".equals(cmd)) {
                    group(s, pos);
                    out.append(' ');
                } else if ("phantom".equals(cmd) || "hphantom".equals(cmd)
                        || "vphantom".equals(cmd)) {
                    group(s, pos);
                    out.append(' ');
                } else if ("not".equals(cmd)) {
                    skipSpace(s, pos);
                    if (pos[0] < s.length() && s.charAt(pos[0]) == '=') {
                        out.append('≠');
                        pos[0]++;
                    }
                } else if ("boxed".equals(cmd)) {
                    out.append('[').append(formatExpr(group(s, pos))).append(']');
                } else if ("left".equals(cmd) || "right".equals(cmd)) {
                    skipSpace(s, pos);
                    if (pos[0] < s.length()) {
                        char d = s.charAt(pos[0]);
                        if (d == '\\') {
                            pos[0]++;
                            if (pos[0] < s.length()) {
                                String ds = SYMBOLS.get(String.valueOf(s.charAt(pos[0])));
                                out.append(ds == null ? s.charAt(pos[0]) : ds);
                                pos[0]++;
                            }
                        } else if (d != '.' && d != '|') {
                            out.append(d);
                            pos[0]++;
                        } else if (d == '|') {
                            out.append('|');
                            pos[0]++;
                        }
                    }
                } else if ("quad".equals(cmd) || "qquad".equals(cmd)
                        || "enspace".equals(cmd) || "thinspace".equals(cmd)) {
                    out.append("  ");
                } else if ("begin".equals(cmd) || "end".equals(cmd)) {
                    group(s, pos);
                    out.append('\n');
                } else if (SYMBOLS.containsKey(cmd)) {
                    out.append(SYMBOLS.get(cmd));
                    skipSpace(s, pos);
                } else {
                    // Keep the UI clean, but remember the command so the
                    // diagnostics page can show what still needs support.
                    UNKNOWN.add(cmd);
                    skipSpace(s, pos);
                }
                i = pos[0];
                continue;
            }
            if (ch == '{') {
                int[] pos = {i};
                out.append(formatExpr(group(s, pos)));
                i = pos[0];
                continue;
            }
            if (ch == '}') {
                i++;
                continue;
            }
            if (ch == '^' || ch == '_') {
                if (ch == '^' && s.startsWith("\\circ", i + 1)) {
                    out.append('°');
                    i += 6;
                    continue;
                }
                if (ch == '^' && s.startsWith("\\degree", i + 1)) {
                    out.append('°');
                    i += 8;
                    continue;
                }
                if (ch == '^' && s.startsWith("\\prime\\prime", i + 1)) {
                    out.append("″");
                    i += 13;
                    continue;
                }
                if (ch == '^' && s.startsWith("\\prime", i + 1)) {
                    out.append("′");
                    i += 7;
                    continue;
                }
                int[] pos = {i + 1};
                String a = group(s, pos);
                String simple = formatExpr(a);
                String m = ch == '^' ? superscript(simple) : subscript(simple);
                if (m != null) out.append(m);
                else out.append(ch == '^' ? "^(" : "_(").append(simple).append(')');
                i = pos[0];
                continue;
            }
            if (ch == '&') {
                i++;
                continue;
            }
            out.append(ch);
            i++;
        }
        return out.toString();
    }

    /** Normalize the informal math shorthand models often emit. */
    public static String normalizePlainMath(String s) {
        if (s == null || s.isEmpty()) return "";
        String t = s
                .replaceAll("(?<![\\\\A-Za-z])triangle", "△")
                .replaceAll("(?<![\\\\A-Za-z])pi(?![A-Za-z])", "π")
                .replace("->", "→").replace("=>", "⇒")
                .replace(">=", "≥").replace("<=", "≤").replace("!=", "≠");

        // /pi3 -> π/3, including the common malformed leading slash.
        Matcher lead = Pattern.compile("(?<![A-Za-z0-9])/\\s*π\\s*([0-9]+)")
                .matcher(t);
        StringBuffer leadOut = new StringBuffer();
        while (lead.find()) {
            lead.appendReplacement(leadOut, Matcher.quoteReplacement(
                    FRAC_START + "π" + FRAC_SEP + lead.group(1) + FRAC_END));
        }
        lead.appendTail(leadOut);
        t = leadOut.toString();

        // a/sinA, π/3, 1/2: keep the operands as a real fraction span.
        Matcher frac = Pattern.compile(
                "(?<![\\w\\uE001\\uE002\\uE003])([A-Za-z0-9π]+)\\s*/\\s*([A-Za-z0-9π]+)(?![\\w])")
                .matcher(t);
        StringBuffer fracOut = new StringBuffer();
        while (frac.find()) {
            frac.appendReplacement(fracOut, Matcher.quoteReplacement(
                    FRAC_START + frac.group(1) + FRAC_SEP + frac.group(2) + FRAC_END));
        }
        frac.appendTail(fracOut);
        t = fracOut.toString();

        // sqrt(x) and sqrt3 are common plain-text renderings.
        t = t.replaceAll("(?<![\\\\A-Za-z])sqrt\\s*\\(([^()]*)\\)",
                SQRT_START + "$1" + SQRT_END);
        t = t.replaceAll("(?<![\\\\A-Za-z])sqrt\\s*([0-9A-Za-z])",
                SQRT_START + "$1" + SQRT_END);

        // bsinA -> b sin A, asinB -> a sin B, etc.
        t = t.replaceAll("(?<=[A-Za-z0-9])(sin|cos|tan|cot|sec|csc|log|ln)(?=[A-Z(])", " $1");
        t = t.replaceAll("(sin|cos|tan|cot|sec|csc|log|ln)(?=[A-Z])", "$1 ");
        return t;
    }

    /** Flatten nested formula markers into ordinary text for custom spans. */
    public static String flattenMarkers(String s) {
        if (s == null || s.isEmpty()) return "";
        String prev;
        do {
            prev = s;
            s = flattenSqrt(s);
            s = flattenFractions(s);
        } while (!s.equals(prev));
        return s.replace(String.valueOf(FRAC_SEP), "/")
                .replace(String.valueOf(FRAC_START), "")
                .replace(String.valueOf(FRAC_END), "")
                .replace(String.valueOf(SQRT_START), "")
                .replace(String.valueOf(SQRT_END), "");
    }

    public static synchronized List<String> drainUnknown() {
        List<String> out = new ArrayList<>(UNKNOWN);
        UNKNOWN.clear();
        return out;
    }

    private static void skipSpace(String s, int[] pos) {
        while (pos[0] < s.length() && Character.isWhitespace(s.charAt(pos[0]))) pos[0]++;
    }

    /** Read a braced group, a command token such as \\pi, or one character. */
    private static String groupToken(String s, int[] pos) {
        skipSpace(s, pos);
        if (pos[0] >= s.length()) return "";
        if (s.charAt(pos[0]) == '{') return group(s, pos);
        if (s.charAt(pos[0]) == '\\') {
            int start = pos[0];
            pos[0]++;
            while (pos[0] < s.length() && Character.isLetter(s.charAt(pos[0]))) pos[0]++;
            if (pos[0] < s.length() && s.charAt(pos[0]) == '{') {
                int[] p = {pos[0]};
                group(s, p);
                pos[0] = p[0];
            }
            return s.substring(start, pos[0]);
        }
        char c = s.charAt(pos[0]++);
        return String.valueOf(c);
    }

    /** Read a braced group, or the next single character. */
    private static String group(String s, int[] pos) {
        skipSpace(s, pos);
        if (pos[0] >= s.length()) return "";
        if (s.charAt(pos[0]) != '{') {
            char c = s.charAt(pos[0]++);
            return String.valueOf(c);
        }
        int start = pos[0] + 1;
        int depth = 1;
        int i = start;
        while (i < s.length() && depth > 0) {
            char c = s.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') depth--;
            i++;
        }
        pos[0] = i;
        return depth == 0 ? s.substring(start, i - 1) : s.substring(start);
    }

    private static String slashFractions(String s) {
        // Plain "1/2" in a problem statement is a fraction too. Keep it to
        // simple single operands so prose, dates and URLs do not get mangled.
        Pattern p = Pattern.compile("(?<![\\w\\uE001\\uE002\\uE003])"
                + "(\\d+(?:\\.\\d+)?|[A-Za-z])\\s*/\\s*"
                + "(\\d+(?:\\.\\d+)?|[A-Za-z])(?![\\w])");
        Matcher m = p.matcher(s);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(b, Matcher.quoteReplacement(""
                    + FRAC_START + m.group(1) + FRAC_SEP + m.group(2) + FRAC_END));
        }
        m.appendTail(b);
        return b.toString();
    }

    private static String flattenSqrt(String s) {
        StringBuilder b = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == SQRT_START) {
                int end = s.indexOf(SQRT_END, i + 1);
                if (end > i) {
                    String inner = s.substring(i + 1, end);
                    b.append("√(").append(flattenSqrt(inner)).append(')');
                    i = end + 1;
                    continue;
                }
            }
            b.append(s.charAt(i++));
        }
        return b.toString();
    }

    private static String flattenFractions(String s) {
        StringBuilder b = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == FRAC_START) {
                int sep = s.indexOf(FRAC_SEP, i + 1);
                int end = sep > i ? s.indexOf(FRAC_END, sep + 1) : -1;
                if (sep > i && end > sep) {
                    b.append(s, i + 1, sep).append('/').append(s, sep + 1, end);
                    i = end + 1;
                    continue;
                }
            }
            b.append(s.charAt(i++));
        }
        return b.toString();
    }

    private static String decorate(String s, char mark) {
        StringBuilder b = new StringBuilder(s.length() * 2);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c);
            if (!Character.isWhitespace(c)) b.append(mark);
        }
        return b.toString();
    }

    private static String superscript(String s) {
        String map = "0123456789+-=()ni";
        String sup = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱ";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            int k = map.indexOf(s.charAt(i));
            if (k < 0) return null;
            b.append(sup.charAt(k));
        }
        return b.toString();
    }

    private static String subscript(String s) {
        String map = "0123456789+-=()aehijklmnoprstuvx";
        String sub = "₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎ₐₑₕᵢⱼₖₗₘₙₒₚᵣₛₜᵤᵥₓ";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            int k = map.indexOf(s.charAt(i));
            if (k < 0) return null;
            b.append(sub.charAt(k));
        }
        return b.toString();
    }
}
