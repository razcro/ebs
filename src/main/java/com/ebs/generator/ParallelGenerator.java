package com.ebs.generator;

import com.ebs.model.Publication;
import com.ebs.model.Subscription;
import com.ebs.model.SubscriptionField;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;

/**
 * Parallelizes generation using a fixed thread pool.
 *
 * Publications: each thread independently generates its chunk (fully stateless).
 *
 * Subscriptions:
 *   1. The PLAN (which fields + which operators go to which subscription index) is computed
 *      once, sequentially, using SubscriptionGenerator.computePlan(). This guarantees
 *      globally exact field and equality-operator counts.
 *   2. VALUE generation (string formatting, random picks) is then split across threads.
 *      Each thread gets its own Random seeded deterministically so there is no contention.
 *
 * This way the expensive string-generation work is parallelized while exactness is
 * preserved — no per-chunk rounding accumulation.
 */
public class ParallelGenerator {

    private final GeneratorConfig config;

    public ParallelGenerator(GeneratorConfig config) {
        this.config = config;
    }

    // -------------------------------------------------------------------------
    // Publications
    // -------------------------------------------------------------------------

    public List<Publication> generatePublications() throws InterruptedException, ExecutionException {
        int numThreads = config.getNumThreads();
        int total = config.getNumPublications();
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        List<Future<List<Publication>>> futures = new ArrayList<>();

        int chunkSize = total / numThreads;
        int remainder = total % numThreads;

        for (int t = 0; t < numThreads; t++) {
            int count = chunkSize + (t == numThreads - 1 ? remainder : 0);
            final long seed = t * 1000L + 42L;
            futures.add(executor.submit(() -> new PublicationGenerator(seed).generate(count)));
        }

        List<Publication> result = collectResults(futures, total);
        executor.shutdown();
        return result;
    }

    // -------------------------------------------------------------------------
    // Subscriptions
    // -------------------------------------------------------------------------

    public List<Subscription> generateSubscriptions() throws InterruptedException, ExecutionException {
        int numThreads = config.getNumThreads();
        int total = config.getNumSubscriptions();

        // Step 1: compute the global plan (sequential, exact counts guaranteed)
        SubscriptionGenerator planner = new SubscriptionGenerator(config, 99L);
        List<List<String[]>> plan = planner.computePlan(total);

        // Step 2: parallelize value generation over chunks of the plan
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        List<Future<List<Subscription>>> futures = new ArrayList<>();

        int chunkSize = total / numThreads;
        int remainder = total % numThreads;

        for (int t = 0; t < numThreads; t++) {
            int start = t * chunkSize;
            int end = start + chunkSize + (t == numThreads - 1 ? remainder : 0);
            final long seed = t * 2000L + 77L;
            final List<List<String[]>> planRef = plan;

            futures.add(executor.submit(() -> {
                Random rng = new Random(seed);
                List<Subscription> chunk = new ArrayList<>(end - start);
                for (int i = start; i < end; i++) {
                    List<String[]> fieldOps = planRef.get(i);
                    List<SubscriptionField> fields = new ArrayList<>(fieldOps.size());
                    for (String[] fo : fieldOps) {
                        fields.add(new SubscriptionField(fo[0], fo[1],
                                SubscriptionGenerator.generateValue(fo[0], rng)));
                    }
                    chunk.add(new Subscription(fields));
                }
                return chunk;
            }));
        }

        List<Subscription> result = collectResults(futures, total);
        executor.shutdown();
        return result;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static <T> List<T> collectResults(List<Future<List<T>>> futures, int capacity)
            throws InterruptedException, ExecutionException {
        List<T> result = new ArrayList<>(capacity);
        for (Future<List<T>> f : futures) result.addAll(f.get());
        return result;
    }
}
