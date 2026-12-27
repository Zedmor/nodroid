package org.nodroid.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline search and a bounded compiler for owner-specified ranking preferences. */
public final class SearchEngine {
    private SearchEngine() {}

    public static final class Proposal {
        public final String program, query, summary, evidence;

        public Proposal(String program, String query, String summary, String evidence) {
            this.program = program;
            this.query = query;
            this.summary = summary;
            this.evidence = evidence;
        }
    }

    private static final int MAX_RULES = 32;
    private static final int MAX_TEXT = 512;
    private static final String VERSION = "nodroid/1";
    private static final String SCOPE = "(?: (?:for|when I (?:type|search for)) (.+))?";
    private static final Pattern FIRST = Pattern.compile(
        "(?:show|put|rank|move) (.+?) first" + SCOPE, Pattern.CASE_INSENSITIVE);
    private static final Pattern PREFER = Pattern.compile(
        "prefer (.+?)" + SCOPE, Pattern.CASE_INSENSITIVE);

    private static final Pattern SPACES = Pattern.compile(" +");

    private static String normalize(String text) {
        String trimmed = text.trim();
        if (trimmed.contains("  ")) trimmed = SPACES.matcher(trimmed).replaceAll(" ");
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private static String unquote(String text) {
        if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\""))
                || (text.startsWith("'") && text.endsWith("'"))
                || (text.startsWith("“") && text.endsWith("”")))) {
            return text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

    private static boolean valid(String text) {
        if (text == null || text.length() > MAX_TEXT) return false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i))) return false;
        }
        return true;
    }

    /** The only instruction is move an existing result to the front. Empty scope applies globally. */
    private static String encode(Map<String, String> rules) {
        StringBuilder program = new StringBuilder(VERSION);
        for (Map.Entry<String, String> rule : rules.entrySet()) {
            program.append('\n').append(rule.getKey()).append('\t').append(rule.getValue());
        }
        return program.toString();
    }

    private static IllegalArgumentException invalidProgram() {
        return new IllegalArgumentException(
            "The saved ranking could not be read. Restore the default ranking.");
    }

    private static Map<String, String> decode(String program) {
        Map<String, String> rules = new LinkedHashMap<>();
        if ("".equals(program)) return rules;
        if (program == null || program.length() > VERSION.length() + MAX_RULES * (MAX_TEXT * 2 + 2))
            throw invalidProgram();
        String[] rows = program.split("\n", MAX_RULES + 2);
        if (!VERSION.equals(rows[0]) || rows.length < 2 || rows.length > MAX_RULES + 1) throw invalidProgram();
        for (int i = 1; i < rows.length; i++) {
            int tab = rows[i].indexOf('\t');
            if (tab < 0) throw invalidProgram();
            String query = rows[i].substring(0, tab);
            String label = rows[i].substring(tab + 1);
            if (!valid(query) || !valid(label) || label.trim().isEmpty()
                    || !normalize(query).equals(query) || !normalize(label).contains(query)
                    || rules.put(query, label) != null) throw invalidProgram();
        }
        return rules;
    }

    /** Matches prefixes before other substrings, then promotes at most one matching app. */
    public static List<String> rank(List<String> labels, String query, String program) {
        String key = normalize(query);
        TreeSet<String> prefix = sortedLabels();
        TreeSet<String> other = sortedLabels();
        for (String label : labels) {
            String name = normalize(label);
            if (name.startsWith(key)) prefix.add(label);
            else if (name.contains(key)) other.add(label);
        }
        List<String> results = new ArrayList<>(prefix);
        results.addAll(other);
        try {
            Map<String, String> rules = decode(program);
            String preferred = rules.get(key);
            if (preferred == null || !results.contains(preferred)) preferred = rules.get("");
            if (preferred != null && results.remove(preferred)) results.add(0, preferred);
        } catch (IllegalArgumentException invalidProgram) {
            // Leave the complete baseline intact if ANY instruction was invalid.
        }
        return results;
    }

    private static TreeSet<String> sortedLabels() {
        return new TreeSet<>((a, b) -> {
            int byName = String.CASE_INSENSITIVE_ORDER.compare(a, b);
            return byName == 0 ? a.compareTo(b) : byName;
        });
    }

    /** Immutable catalog snapshot for interactive search. Rebuild on app or preference changes. */
    public static final class Index {
        private final String[] labels;
        private final String[] names;
        private final Map<String, String> rules;

        public Index(List<String> catalog, String program) {
            TreeSet<String> sorted = sortedLabels();
            sorted.addAll(catalog);
            labels = sorted.toArray(new String[sorted.size()]);
            names = new String[labels.length];
            for (int i = 0; i < labels.length; i++) names[i] = normalize(labels[i]);

            Map<String, String> parsed;
            try {
                parsed = decode(program);
            } catch (IllegalArgumentException invalidProgram) {
                parsed = new LinkedHashMap<>();
            }
            // Allow the global rule to take over if a scoped target has been uninstalled.
            parsed.values().retainAll(sorted);
            rules = parsed;
        }

        public List<String> rank(String query) {
            String key = normalize(query);
            List<String> results;
            if (key.isEmpty()) {
                results = new ArrayList<>(Arrays.asList(labels));
            } else {
                results = new ArrayList<>();
                List<String> other = null;
                // Stable partition of already sorted labels, with one substring search per app.
                for (int i = 0; i < labels.length; i++) {
                    int offset = names[i].indexOf(key);
                    if (offset == 0) results.add(labels[i]);
                    else if (offset > 0) {
                        if (other == null) other = new ArrayList<>();
                        other.add(labels[i]);
                    }
                }
                if (other != null) results.addAll(other);
            }
            String preferred = rules.get(key);
            if (preferred == null) preferred = rules.get("");
            if (preferred != null && results.remove(preferred)) results.add(0, preferred);
            return results;
        }
    }

    /** Creates a candidate in memory. Only the owner can choose to persist it. */
    public static Proposal propose(List<String> labels, String request, String currentProgram) {
        if (!valid(request)) throw new IllegalArgumentException("Use one short, single-line request.");
        String text = SPACES.matcher(request.trim()).replaceAll(" ");
        Matcher instruction = FIRST.matcher(text);
        if (!instruction.matches()) instruction = PREFER.matcher(text);
        if (!instruction.matches()) {
            throw new IllegalArgumentException("Try “Put Camera first” or “Prefer Maps for ma”.");
        }
        String target = resolve(labels, unquote(instruction.group(1)));
        String scope = instruction.group(2);
        String query = scope == null ? "" : normalize(unquote(scope));
        if ((scope != null && query.isEmpty()) || !normalize(target).contains(query)) {
            throw new IllegalArgumentException("Use a search term found in " + target + ".");
        }
        Map<String, String> rules = decode(currentProgram);
        if (target.equals(rules.put(query, target))) {
            throw new IllegalArgumentException("That preference is already installed.");
        }
        if (rules.size() > MAX_RULES) {
            throw new IllegalArgumentException("All 32 preferences are in use. Replace an existing one.");
        }
        String program = encode(rules);
        List<String> before = rank(labels, query, currentProgram);
        int position = before.indexOf(target) + 1;
        // Replacing a preference restores the old target's natural position.
        List<String> baseline = rank(labels, query, "");
        baseline.remove(target);
        baseline.add(0, target);
        verify(position > 0 && rank(labels, query, program).equals(baseline));
        verify(decode(program).equals(rules));
        String other = query + " sample";
        if (other.equals(target)) other += " 2";
        verify(rank(Arrays.asList(other, target, target), query, program)
                .equals(Arrays.asList(target, other)));
        verify(rank(new ArrayList<String>(), query, program).isEmpty());

        String summary = query.isEmpty() ? target + " first by default"
                : target + " first for “" + query + "”";
        String evidence = position == 1 ? "Already first in this preview" : "Rank " + position + " → 1";
        return new Proposal(program, query, summary, evidence + " · " + before.size()
                + (before.size() == 1 ? " match" : " matches") + " · 4 checks passed");
    }

    private static String resolve(List<String> labels, String name) {
        if (valid(name) && !name.trim().isEmpty()) {
            if (labels.contains(name)) return name;
            String found = null;
            String key = normalize(name);
            for (String label : labels) {
                if (!valid(label) || !normalize(label).equals(key)) continue;
                if (found != null && !found.equals(label))
                    throw new IllegalArgumentException("Use the exact capitalization of the app name.");
                found = label;
            }
            if (found != null) return found;
        }
        throw new IllegalArgumentException("Use an app name exactly as it appears in search.");
    }

    private static void verify(boolean passed) {
        if (!passed) throw new IllegalArgumentException("The candidate failed its local checks.");
    }
}
