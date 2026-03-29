package com.ebs;

import com.ebs.generator.GeneratorConfig;
import com.ebs.generator.ParallelGenerator;
import com.ebs.generator.PublicationGenerator;
import com.ebs.generator.SubscriptionGenerator;
import com.ebs.model.Publication;
import com.ebs.model.Subscription;

import java.io.*;
import java.util.List;
import java.util.Map;

/**
 * Homework 1 - Event-Based Systems
 *
 * Generates balanced sets of publications and subscriptions with configurable:
 *  - total message counts
 *  - field frequency weights in subscriptions
 *  - equality operator frequency for specific fields
 *
 * Also benchmarks sequential vs parallel generation with different thread counts.
 */
public class Main {

    public static void main(String[] args) throws Exception {
        // ---- Configuration ----
        // You can tweak these parameters

        int numPublications  = 10_000;
        int numSubscriptions = 10_000;

        // Probability [0,1] that each field appears in a subscription
        Map<String, Double> fieldFreqs = Map.of(
                "company",   0.9,
                "value",     0.7,
                "drop",      0.4,
                "variation", 0.5,
                "date",      0.3
        );

        // Probability [0,1] that "=" is used for a given field (at least company has a high eq weight)
        Map<String, Double> eqFreqs = Map.of(
                "company",   0.8,
                "value",     0.2,
                "drop",      0.1,
                "variation", 0.1,
                "date",      0.5
        );

        // GeneratorConfig constructor validates sum(fieldFreqs) >= 1.0 and throws if not.
        double freqSum = fieldFreqs.values().stream().mapToDouble(Double::doubleValue).sum();

        System.out.println("=== EBS Homework 1 - Generator ===");
        System.out.println("Publications : " + numPublications);
        System.out.println("Subscriptions: " + numSubscriptions);
        System.out.printf ("Field freq sum: %.2f (%.0f%%) -- must be >= 100%% to avoid empty subscriptions%n",
                freqSum, freqSum * 100);
        System.out.println();

        // ---- Sequential generation ----
        System.out.println("--- Sequential generation ---");

        long t0 = System.currentTimeMillis();

        GeneratorConfig seqConfig = buildConfig(numPublications, numSubscriptions, fieldFreqs, eqFreqs, 1);

        PublicationGenerator pubGen = new PublicationGenerator(42L);
        List<Publication> publications = pubGen.generate(numPublications);

        SubscriptionGenerator subGen = new SubscriptionGenerator(seqConfig, 99L);
        List<Subscription> subscriptions = subGen.generate(numSubscriptions);

        long seqTime = System.currentTimeMillis() - t0;

        System.out.printf("Time (1 thread): %d ms%n", seqTime);
        printStats(subscriptions, fieldFreqs, eqFreqs);
        writePublications(publications, "output/publications.txt");
        writeSubscriptions(subscriptions, "output/subscriptions.txt");
        System.out.println("Output written to output/publications.txt and output/subscriptions.txt");
        System.out.println();

        // ---- Parallel generation (multiple thread counts) ----
        int[] threadCounts = {2, 4, 8};

        for (int threads : threadCounts) {
            System.out.println("--- Parallel generation (" + threads + " threads) ---");
            GeneratorConfig cfg = buildConfig(numPublications, numSubscriptions, fieldFreqs, eqFreqs, threads);
            ParallelGenerator pg = new ParallelGenerator(cfg);

            long tp0 = System.currentTimeMillis();
            List<Publication> pubs = pg.generatePublications();
            List<Subscription> subs = pg.generateSubscriptions();
            long parallelTime = System.currentTimeMillis() - tp0;

            System.out.printf("Time (%d threads): %d ms%n", threads, parallelTime);
            System.out.printf("Speedup vs sequential: %.2fx%n", (double) seqTime / parallelTime);
            printStats(subs, fieldFreqs, eqFreqs);
            System.out.println();
        }
    }

    /**
     * Build a GeneratorConfig with all field and equality frequencies set.
     */
    private static GeneratorConfig buildConfig(int numPubs, int numSubs,
                                                Map<String, Double> fieldFreqs,
                                                Map<String, Double> eqFreqs,
                                                int threads) {
        GeneratorConfig.Builder builder = new GeneratorConfig.Builder()
                .numPublications(numPubs)
                .numSubscriptions(numSubs)
                .numThreads(threads);
        fieldFreqs.forEach(builder::fieldFrequency);
        eqFreqs.forEach(builder::equalityFrequency);
        return builder.build();
    }

    /**
     * Print exact counts vs expected counts for field and equality-operator distribution.
     * With the slot-assignment algorithm these should match exactly (or differ by at most 1 due to rounding).
     */
    private static void printStats(List<Subscription> subscriptions,
                                    Map<String, Double> expectedFieldFreqs,
                                    Map<String, Double> expectedEqFreqs) {
        int total = subscriptions.size();
        if (total == 0) return;

        System.out.println("  Exact counts (actual / expected):");
        String[] fields = {"company", "value", "drop", "variation", "date"};

        for (String field : fields) {
            long withField = subscriptions.stream()
                    .filter(s -> s.getFields().stream().anyMatch(f -> f.getFieldName().equals(field)))
                    .count();
            long withEq = subscriptions.stream()
                    .filter(s -> s.getFields().stream()
                            .anyMatch(f -> f.getFieldName().equals(field) && f.getOperator().equals("=")))
                    .count();

            int expectedField = (int) Math.round(total * expectedFieldFreqs.getOrDefault(field, 0.5));
            int expectedEq    = (int) Math.round(expectedField * expectedEqFreqs.getOrDefault(field, 0.0));

            String fieldMatch = (withField == expectedField) ? "OK" : "DIFF";
            String eqMatch    = (withEq    == expectedEq)    ? "OK" : "DIFF";

            System.out.printf("    %-12s field: %5d / %5d [%s]  |  eq: %5d / %5d [%s]%n",
                    field, withField, expectedField, fieldMatch, withEq, expectedEq, eqMatch);
        }
    }

    /**
     * Write publications to a text file.
     */
    private static void writePublications(List<Publication> publications, String filename) throws IOException {
        new File(filename).getParentFile().mkdirs();
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filename))) {
            for (Publication p : publications) {
                bw.write(p.toString());
                bw.newLine();
            }
        }
    }

    /**
     * Write subscriptions to a text file.
     */
    private static void writeSubscriptions(List<Subscription> subscriptions, String filename) throws IOException {
        new File(filename).getParentFile().mkdirs();
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filename))) {
            for (Subscription s : subscriptions) {
                bw.write(s.toString());
                bw.newLine();
            }
        }
    }
}
