package org.nodroid.search;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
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
        System.out.println("EngineTest passed (" + checks + " checks)");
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
