package team.sprintory_backend.jiraimport.services;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A bounded converter for the Jira CSV wiki dialect. No HTML parsing or external content fetching. */
public final class JiraWikiMarkup {
    private JiraWikiMarkup() {}
    private static final Pattern HEADING = Pattern.compile("h([1-3])\\. (.*)");
    private static final Pattern LIST = Pattern.compile("([*#]{1,7})[ \\t]+(.*)");
    private static final Pattern NUMBER = Pattern.compile("([1-9][0-9]{0,8})\\.[ \\t]+(.*)");
    private static final Pattern CODE = Pattern.compile("\\{(code|noformat)(?::([a-zA-Z0-9+#-]{1,30}))?}");
    private static final Map<Character, String> MARKS = Map.of('*', "bold", '_', "italic", '+', "underline", '-', "strike");
    private static final int MAX_INLINE = 16_384;

    private static Map<String, Object> node(String type) {
        Map<String, Object> n = new LinkedHashMap<>(); n.put("type", type); return n;
    }
    private static Map<String, Object> block(String type, List<Map<String, Object>> children) {
        Map<String, Object> n = node(type); if (!children.isEmpty() || type.equals("doc")) n.put("content", children); return n;
    }
    private static Map<String, Object> attrs(Map<String, Object> n, String key, Object value) {
        n.put("attrs", Map.of(key, value)); return n;
    }
    private static Map<String, Object> text(String value, List<Map<String, Object>> marks) {
        Map<String, Object> n = node("text"); n.put("text", value); if (!marks.isEmpty()) n.put("marks", marks); return n;
    }
    private static Map<String, Object> paragraph(String s) { return block("paragraph", inline(s, List.of(), 0)); }
    private static Map<String, Object> plainParagraph(String s) {
        return block("paragraph", s.isEmpty() ? List.of() : List.of(text(s, List.of())));
    }
    public static Map<String, Object> convert(String source) {
        if (source == null || source.isBlank()) return null;
        return block("doc", new Parser(source.split("\\R", -1)).blocks());
    }
    private record ListLine(String path, int number, String value) {}
    private static ListLine listLine(String line) {
        Matcher m = LIST.matcher(line);
        if (m.matches()) return new ListLine(m.group(1), 0, m.group(2));
        m = NUMBER.matcher(line);
        return m.matches() ? new ListLine("#", Integer.parseInt(m.group(1)), m.group(2)) : null;
    }
    private static final class Parser {
        final String[] lines; int pos; final Set<String> noCodeClose = new HashSet<>();
        Parser(String[] lines) { this.lines = lines; }
        List<Map<String, Object>> blocks() {
            List<Map<String, Object>> out = new ArrayList<>();
            while (pos < lines.length) {
                String line = lines[pos];
                Matcher code = CODE.matcher(line.strip());
                if (code.matches() && !noCodeClose.contains(code.group(1))) {
                    String end = "{" + code.group(1) + "}";
                    int close = pos + 1;
                    while (close < lines.length && !lines[close].strip().equals(end)) close++;
                    if (close < lines.length) {
                        String value = String.join("\n", Arrays.copyOfRange(lines, pos + 1, close));
                        Map<String, Object> n = block("codeBlock", value.isEmpty() ? List.of() : List.of(text(value, List.of())));
                        if (code.group(2) != null) attrs(n, "language", code.group(2).toLowerCase(Locale.ROOT));
                        out.add(n); pos = close + 1; continue;
                    }
                    noCodeClose.add(code.group(1));
                }
                Matcher heading = HEADING.matcher(line);
                if (heading.matches()) {
                    out.add(attrs(block("heading", inline(heading.group(2), List.of(), 0)), "level", Integer.parseInt(heading.group(1)))); pos++; continue;
                }
                ListLine item = listLine(line);
                if (item != null && item.path.length() == 1) { out.add(list(item.path)); continue; }
                if (tableCells(line) != null) {
                    int start = pos;
                    List<Map<String, Object>> rows = new ArrayList<>();
                    int width = tableCells(line).size();
                    while (pos < lines.length) {
                        List<String> cells = tableCells(lines[pos]);
                        if (cells == null) break;
                        if (cells.size() != width) { // malformed table: keep every original line, no discarded cells
                            while (pos < lines.length && tableCells(lines[pos]) != null) pos++;
                            for (int i = start; i < pos; i++) out.add(plainParagraph(lines[i]));
                            rows.clear(); break;
                        }
                        String type = lines[pos].startsWith("||") ? "tableHeader" : "tableCell";
                        rows.add(block("tableRow", cells.stream().map(cell -> block(type, List.of(paragraph(cell.strip())))).toList())); pos++;
                    }
                    if (!rows.isEmpty()) out.add(block("table", rows));
                    continue;
                }
                if (line.equals("----")) out.add(node("horizontalRule"));
                else if (line.startsWith("bq. ")) out.add(block("blockquote", List.of(paragraph(line.substring(4)))));
                else out.add(paragraph(line));
                pos++;
            }
            return out;
        }
        Map<String, Object> list(String path) {
            List<Map<String, Object>> items = new ArrayList<>();
            boolean ordered = path.endsWith("#");
            ListLine first = listLine(lines[pos]);
            int start = first.number == 0 ? 1 : first.number;
            long expected = start;
            while (pos < lines.length) {
                ListLine item = listLine(lines[pos]);
                if (item == null || !item.path.equals(path) || (item.number != 0 && item.number != expected)) break;
                pos++; expected++;
                List<Map<String, Object>> content = new ArrayList<>(); content.add(paragraph(item.value));
                while (pos < lines.length) {
                    ListLine next = listLine(lines[pos]);
                    if (next == null || next.path.length() != path.length() + 1 || !next.path.startsWith(path)) break;
                    content.add(list(next.path));
                }
                items.add(block("listItem", content));
            }
            Map<String, Object> n = block(ordered ? "orderedList" : "bulletList", items);
            return ordered ? attrs(n, "start", start) : n;
        }
    }
    /** A simple rectangular wiki table; escaped pipes and pipes within inline code/links are not delimiters. */
    private static List<String> tableCells(String line) {
        if (!line.startsWith("|")) return null;
        String sep = line.startsWith("||") ? "||" : "|";
        if (line.length() <= sep.length() * 2 || !line.endsWith(sep)) return null;
        List<String> cells = new ArrayList<>(); int start = sep.length(); boolean code = false, link = false;
        for (int i = start; i < line.length();) {
            if (line.charAt(i) == '\\' && i + 1 < line.length()) { i += 2; continue; }
            if (line.startsWith("{{", i)) { code = true; i += 2; continue; }
            if (line.startsWith("}}", i) && code) { code = false; i += 2; continue; }
            if (!code && line.charAt(i) == '[') link = true;
            if (!code && line.charAt(i) == ']') link = false;
            if (!code && !link && line.startsWith(sep, i)) { cells.add(line.substring(start, i)); i += sep.length(); start = i; }
            else i++;
        }
        return start == line.length() && !cells.isEmpty() ? cells : null;
    }
    private static boolean opening(String s, int i) {
        return i + 1 < s.length() && !Character.isWhitespace(s.charAt(i + 1))
                && (i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1)));
    }
    private static boolean closing(String s, int i) {
        return i > 0 && !Character.isWhitespace(s.charAt(i - 1))
                && (i + 1 == s.length() || !Character.isLetterOrDigit(s.charAt(i + 1)));
    }
    private static void flush(List<Map<String, Object>> out, StringBuilder buffer, List<Map<String, Object>> marks) {
        if (!buffer.isEmpty()) { out.add(text(buffer.toString(), marks)); buffer.setLength(0); }
    }
    private static List<Map<String, Object>> inline(String s, List<Map<String, Object>> marks, int depth) {
        try { return inline(s, marks, depth, new int[]{Math.max(1, s.length()) * 64}); }
        catch (ComplexLine ignored) { return s.isEmpty() ? List.of() : List.of(text(s, marks)); }
    }
    private static final class ComplexLine extends RuntimeException { }
    private static List<Map<String, Object>> inline(String s, List<Map<String, Object>> marks, int depth, int[] budget) {
        if (s.isEmpty()) return List.of();
        if (depth >= 6 || s.length() > MAX_INLINE) return List.of(text(s, marks));
        List<Map<String, Object>> out = new ArrayList<>(); StringBuilder buffer = new StringBuilder();
        for (int i = 0; i < s.length();) {
            if (--budget[0] < 0) throw new ComplexLine();
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == '\\') { flush(out, buffer, marks); out.add(node("hardBreak")); i += 2; continue; }
                if ("*_+-{}[]|".indexOf(next) >= 0) { buffer.append(next); i += 2; continue; }
            }
            if (s.startsWith("{{", i)) {
                int end = find(s, "}}", i + 2, budget);
                if (end > i + 2 && s.charAt(i + 2) == '{' && end + 2 < s.length() && s.charAt(end + 2) == '}') end++;
                if (end > i + 2) { flush(out, buffer, marks); out.add(text(s.substring(i + 2, end), List.of(node("code")))); i = end + 2; continue; }
            }
            if (ch == '[') {
                int end = find(s, "]", i + 1, budget);
                if (end > i + 1) {
                    String target = s.substring(i + 1, end); int pipe = target.lastIndexOf('|');
                    String label = pipe < 0 ? target : target.substring(0, pipe);
                    String href = pipe < 0 ? target : target.substring(pipe + 1);
                    if (safeLink(href) && !label.isEmpty() && marks.stream().noneMatch(m -> m.get("type").equals("link"))) {
                        flush(out, buffer, marks); List<Map<String, Object>> next = new ArrayList<>(marks);
                        next.add(attrs(node("link"), "href", href)); out.add(text(label, next)); i = end + 1; continue;
                    }
                    // Jira issue/user references and unsafe or unknown links remain literal.
                    buffer.append(s, i, end + 1); i = end + 1; continue;
                }
            }
            String mark = MARKS.get(ch);
            if (mark != null && opening(s, i) && marks.stream().noneMatch(m -> m.get("type").equals(mark))) {
                int end = i + 1;
                for (; end < s.length(); end++) {
                    if (--budget[0] < 0) throw new ComplexLine();
                    if (s.charAt(end) == '\\') { end++; continue; }
                    if (s.startsWith("{{", end)) { int codeEnd = find(s, "}}", end + 2, budget); if (codeEnd >= 0) { end = codeEnd + 1; continue; } }
                    if (s.charAt(end) == ch && end > i + 1 && closing(s, end)) break;
                }
                if (end < s.length()) {
                    flush(out, buffer, marks); List<Map<String, Object>> next = new ArrayList<>(marks); next.add(node(mark));
                    out.addAll(inline(s.substring(i + 1, end), next, depth + 1, budget)); i = end + 1; continue;
                }
            }
            buffer.append(ch); i++;
        }
        flush(out, buffer, marks); return out;
    }
    private static int find(String s, String delimiter, int from, int[] budget) {
        for (int i = from; i <= s.length() - delimiter.length(); i++) {
            if (--budget[0] < 0) throw new ComplexLine();
            if (s.startsWith(delimiter, i)) return i;
        }
        return -1;
    }
    private static boolean safeLink(String value) {
        if (value.length() > 2000 || value.chars().anyMatch(Character::isWhitespace)) return false;
        try {
            var uri = java.net.URI.create(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return switch (scheme) {
                case "http", "https" -> uri.getHost() != null;
                case "mailto" -> uri.getSchemeSpecificPart() != null && !uri.getSchemeSpecificPart().isBlank();
                default -> false;
            };
        } catch (IllegalArgumentException invalid) { return false; }
    }
}
