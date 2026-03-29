package com.ebs.generator;

import com.ebs.model.Subscription;
import com.ebs.model.SubscriptionField;

import java.util.*;

/**
 * Generates Subscription objects with EXACT field and equality-operator distributions.
 *
 * Core algorithm (computePlan):
 *  1. For each field F compute exactCount = round(N * freq[F]).
 *     Shuffle the N indices and assign the first exactCount to field F.
 *  2. Any subscription left with 0 fields is fixed by SWAPPING a field from a
 *     multi-field subscription — field counts never change, so exactness is preserved.
 *  3. For each field F compute eqCount = round(exactCount * eq[F]).
 *     Shuffle the assigned set and mark the first eqCount as "=".
 *
 * The plan is a List<List<String[]>> where plan.get(i) holds all [fieldName, operator]
 * pairs for subscription i.  Value generation is separate (see generateValue / generate).
 * ParallelGenerator uses computePlan() once, then parallelizes only value generation.
 */
public class SubscriptionGenerator {

    static final String[] ALL_FIELDS = {"company", "value", "drop", "variation", "date"};

    private static final String[] COMPANIES = {
            "Google", "Apple", "Microsoft", "Amazon", "Meta",
            "Tesla", "Netflix", "Nvidia", "Intel", "IBM"
    };

    private static final String[] DATES = {
            "2025-01-15", "2025-02-03", "2025-03-10", "2025-04-22", "2025-05-07",
            "2025-06-18", "2025-07-30", "2025-08-14", "2025-09-25", "2025-10-05"
    };

    private static final String[] NON_EQ_OPS = {">=", "<"};

    private final GeneratorConfig config;
    private final Random random;

    public SubscriptionGenerator(GeneratorConfig config, long seed) {
        this.config = config;
        this.random = new Random(seed);
    }

    public SubscriptionGenerator(GeneratorConfig config) {
        this.config = config;
        this.random = new Random();
    }

    /**
     * Compute the assignment plan for {@code count} subscriptions.
     *
     * Returns a list of size {@code count}. Each element is the list of
     * [fieldName, operator] pairs assigned to that subscription index.
     * Operators are exactly distributed; values are NOT generated here.
     */
    public List<List<String[]>> computePlan(int count) {
        // Phase 1: shuffle-based exact field assignment
        Map<String, List<Integer>> assignments = new LinkedHashMap<>();
        List<Integer> indexPool = new ArrayList<>(count);
        for (int i = 0; i < count; i++) indexPool.add(i);

        for (String fieldName : ALL_FIELDS) {
            double freq = config.getFieldFrequencies().getOrDefault(fieldName, 0.5);
            int exactCount = (int) Math.round(count * freq);

            List<Integer> shuffled = new ArrayList<>(indexPool);
            Collections.shuffle(shuffled, random);

            assignments.put(fieldName, exactCount > 0
                    ? new ArrayList<>(shuffled.subList(0, exactCount))
                    : new ArrayList<>());
        }

        // Phase 2: fix empty subscriptions by swapping (no count changes)
        int[] fieldCount = new int[count];
        for (List<Integer> list : assignments.values()) {
            for (int idx : list) fieldCount[idx]++;
        }

        for (int emptyIdx = 0; emptyIdx < count; emptyIdx++) {
            if (fieldCount[emptyIdx] > 0) continue;

            List<String> shuffledFields = new ArrayList<>(Arrays.asList(ALL_FIELDS));
            Collections.shuffle(shuffledFields, random);
            boolean swapped = false;

            for (String fieldName : shuffledFields) {
                List<Integer> assigned = assignments.get(fieldName);
                for (int i = 0; i < assigned.size(); i++) {
                    int donor = assigned.get(i);
                    if (fieldCount[donor] > 1) {
                        assigned.set(i, emptyIdx);
                        fieldCount[donor]--;
                        fieldCount[emptyIdx]++;
                        swapped = true;
                        break;
                    }
                }
                if (swapped) break;
            }

            if (!swapped) {
                // Extreme edge case: just add to smallest-frequency field
                String field = ALL_FIELDS[ALL_FIELDS.length - 1];
                assignments.get(field).add(emptyIdx);
                fieldCount[emptyIdx]++;
            }
        }

        // Phase 3: assign exact "=" / non-equality operators per field
        // Plan: plan[subIdx] = list of [fieldName, operator]
        @SuppressWarnings("unchecked")
        List<String[]>[] plan = new List[count];
        for (int i = 0; i < count; i++) plan[i] = new ArrayList<>();

        for (String fieldName : ALL_FIELDS) {
            List<Integer> assigned = assignments.get(fieldName);
            if (assigned.isEmpty()) continue;

            double eqFreq = config.getEqualityFrequencies().getOrDefault(fieldName, 0.0);
            int eqCount = (int) Math.round(assigned.size() * eqFreq);

            List<Integer> shuffled = new ArrayList<>(assigned);
            Collections.shuffle(shuffled, random);

            for (int i = 0; i < shuffled.size(); i++) {
                String operator = (i < eqCount) ? "=" : NON_EQ_OPS[random.nextInt(NON_EQ_OPS.length)];
                plan[shuffled.get(i)].add(new String[]{fieldName, operator});
            }
        }

        return Arrays.asList(plan);
    }

    /**
     * Generate a random value for a field (static — usable by ParallelGenerator threads).
     */
    public static String generateValue(String fieldName, Random rng) {
        switch (fieldName) {
            case "company":
                return COMPANIES[rng.nextInt(COMPANIES.length)];
            case "value":
                return String.format("%.2f", 10.0 + rng.nextDouble() * 990.0);
            case "drop":
                return String.format("%.2f", rng.nextDouble() * 50.0);
            case "variation":
                return String.format("%.4f", -1.0 + rng.nextDouble() * 2.0);
            case "date":
                return DATES[rng.nextInt(DATES.length)];
            default:
                return "unknown";
        }
    }

    /**
     * Sequential generation — computes plan then generates values in one pass.
     */
    public List<Subscription> generate(int count) {
        List<List<String[]>> plan = computePlan(count);
        List<Subscription> result = new ArrayList<>(count);
        for (List<String[]> fieldOps : plan) {
            List<SubscriptionField> fields = new ArrayList<>(fieldOps.size());
            for (String[] fo : fieldOps) {
                fields.add(new SubscriptionField(fo[0], fo[1], generateValue(fo[0], random)));
            }
            result.add(new Subscription(fields));
        }
        return result;
    }
}
