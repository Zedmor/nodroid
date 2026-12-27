package org.nodroid.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import static org.nodroid.search.SearchEngine.propose;
import static org.nodroid.search.SearchEngine.rank;

public final class EngineTest {
    private static final List<String> APPS = Collections.unmodifiableList(Arrays.asList(
        "Maps", "Firefox", "Camera", "Files", "Mail", "Google Maps", "Maps", "Notes"));
    private static int checks;

    public static void main(String[] args) {
        Locale.setDefault(new Locale("tr", "TR"));
        equal(rank(APPS, " Ma ", ""), Arrays.asList("Mail", "Maps", "Google Maps"));
        equal(rank(APPS, "FI", ""), Arrays.asList("Files", "Firefox"));
        equal(rank(APPS, "zz", ""), Collections.emptyList());
        SearchEngine.Proposal p = propose(APPS, "Show Maps first when I type ma", "");
        equal(p.query, "ma");
        equal(rank(APPS, "MA", p.program), Arrays.asList("Maps", "Mail", "Google Maps"));
        equal(rank(APPS, "m", p.program), rank(APPS, "m", ""));
        equal(rank(APPS, "", p.program), rank(APPS, "", ""));
        equal(p.evidence.contains("Rank 2 → 1"), true);
        String second = propose(APPS, "Prefer Firefox for fire", p.program).program;
        equal(rank(APPS, "ma", second), rank(APPS, "ma", p.program));
        equal(rank(APPS, "fire", second), Arrays.asList("Firefox"));
        SearchEngine.Proposal global = propose(APPS, "put   camera FIRST", second);
        equal(global.query, "");
        equal(rank(APPS, "", global.program).get(0), "Camera");
        equal(rank(APPS, "m", global.program).get(0), "Camera");
        equal(rank(APPS, "ma", global.program).get(0), "Maps");
        String replacement = propose(APPS, "Prefer “Google Maps” for 'ma'", global.program).program;
        equal(rank(APPS, "ma", replacement), Arrays.asList("Google Maps", "Mail", "Maps"));
        equal(rank(APPS, "ma", global.program).get(0), "Maps");
        equal(rank(Arrays.asList("Mail", "Maps"), "ma", replacement), Arrays.asList("Mail", "Maps"));
        equal(rank(Collections.<String>emptyList(), "", replacement), Collections.emptyList());
        equal(rank(APPS, "ma", p.program + "\nbad"), rank(APPS, "ma", ""));
        equal(rank(APPS, "ma", p.program + "\nma\tGoogle Maps"), rank(APPS, "ma", ""));
        equal(rank(APPS, "ma", p.program.replace("/1", "/2")), rank(APPS, "ma", ""));
        equal(rank(APPS, "ma", null), rank(APPS, "ma", ""));
        reject("Prefer Maps for ma", p.program);
        reject("Prefer Maps for ma", "malformed");
        reject("Prefer Maps for xyz", "");
        reject("Prefer Maps for ''", "");
        reject("Prefer Weather", "");
        reject("Put Maps first\nPut Mail first", "");
        reject("Delete all my apps", "");
        reject("", "");
        String rules = "";
        String name = "abcdefghijklmnopqrstuvwxyz0123456789";
        List<String> one = Arrays.asList(name);
        for (int i = 1; i <= 32; i++) {
            rules = propose(one, "Prefer " + name + " for " + name.substring(0, i), rules).program;
        }
        reject("Put Maps first", rules);
        String fallback = propose(APPS, "Put Maps first", replacement).program;
        checkIndex(Arrays.asList("", p.program, global.program, replacement, fallback,
                replacement.replace("/1", "/2"), replacement + "\nbad", null, rules));
        System.out.println("EngineTest passed (" + checks + " checks)");
    }

    private static void checkIndex(List<String> programs) {
        Random random = new Random(24571L);
        List<String> words = Arrays.asList("Maps", "MAPS", "maps", "Í", "İstanbul", "I",
                "ß", "Σ", "ΟΣ", "カメラ", "地图", "📷", "Café", "Cafe\u0301", "جهات", "  ");
        for (int sample = 0; sample < 32; sample++) {
            List<String> labels = new ArrayList<>();
            List<String> queries = new ArrayList<>(Arrays.asList(
                    "", "   ", "M", " ma ", " FIre", "goOgle   MA", "📷", "カ", "zz", "a"));
            if (sample > 0) {
                labels.addAll(APPS);
                labels.addAll(words);
                if (sample % 2 == 0) labels.remove("Google Maps");
                for (int i = 0; i < sample; i++) {
                    String first = words.get(random.nextInt(words.size()));
                    String second = words.get(random.nextInt(words.size()));
                    labels.add(first + "  " + second);
                    if (i % 4 == 0) queries.add(second);
                }
                Collections.shuffle(labels, random);
            }
            for (String program : programs) {
                List<String> input = new ArrayList<>(labels);
                SearchEngine.Index index = new SearchEngine.Index(input, program);
                input.clear(); // The index owns its snapshot.
                index.rank("").clear(); // Callers may change results without affecting later queries.
                for (String query : queries) {
                    equal(index.rank(query), rank(labels, query, program));
                }
            }
        }
    }

    private static void equal(Object actual, Object expected) {
        if (!expected.equals(actual)) throw new AssertionError(actual + " != " + expected);
        checks++;
    }

    private static void reject(String request, String program) {
        try {
            propose(APPS, request, program);
            throw new AssertionError("Accepted invalid request " + request);
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }
}
