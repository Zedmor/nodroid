package org.nodroid.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Paired synthetic microbenchmark. No installed package names or user queries. */
public final class Benchmark {
    private static final String[] QUERIES = {"", "c", "ca", "cam", "a", "1", "app", "no-match"};
    private static final int WARMUP = 400, SAMPLES = 2000;

    public static void main(String[] args) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < 250; i++) {
            labels.add((i % 4 == 0 ? "Camera" : "App") + " " + i);
        }
        Collections.shuffle(labels, new Random(17));
        String program = SearchEngine.propose(labels, "Prefer Camera 120 for ca", "").program;
        SearchEngine.Index index = new SearchEngine.Index(labels, program);
        long[] baseline = new long[SAMPLES], candidate = new long[SAMPLES];
        // Switch order every query cycle, so each query runs equally often in both orders.
        for (int i = 0; i < WARMUP + SAMPLES; i++) {
            String key = QUERIES[i % QUERIES.length];
            boolean first = (i / QUERIES.length) % 2 == 0;
            long start = System.nanoTime();
            List<String> a = first ? SearchEngine.rank(labels, key, program) : index.rank(key);
            long middle = System.nanoTime();
            List<String> b = first ? index.rank(key) : SearchEngine.rank(labels, key, program);
            long end = System.nanoTime();
            if (!a.equals(b)) throw new AssertionError("Rank mismatch on " + key);
            if (i >= WARMUP) {
                baseline[i - WARMUP] = first ? middle - start : end - middle;
                candidate[i - WARMUP] = first ? end - middle : middle - start;
            }
        }
        Arrays.sort(baseline);
        Arrays.sort(candidate);
        System.out.println("{\"catalog\":" + labels.size() + ",\"samples\":" + SAMPLES
                + ",\"baseline_p50_ns\":" + baseline[SAMPLES / 2 - 1]
                + ",\"baseline_p95_ns\":" + baseline[SAMPLES * 95 / 100 - 1]
                + ",\"indexed_p50_ns\":" + candidate[SAMPLES / 2 - 1]
                + ",\"indexed_p95_ns\":" + candidate[SAMPLES * 95 / 100 - 1] + "}");
    }
}
