package com.ebs.generator;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the generator.
 * - numPublications: how many publications to generate
 * - numSubscriptions: how many subscriptions to generate
 * - fieldFrequencies: for each field, fraction [0,1] of subscriptions that must contain it
 * - equalityFrequencies: for each field, fraction [0,1] of its conditions that must use "="
 * - numThreads: number of threads to use for parallel generation
 *
 * CONSTRAINT: sum(fieldFrequencies) >= 1.0
 *   If the total is below 100%, the slot-assignment algorithm cannot guarantee
 *   every subscription gets at least one field (some slots may be skipped by all shuffles).
 */
public class GeneratorConfig {

    private int numPublications;
    private int numSubscriptions;
    private Map<String, Double> fieldFrequencies;
    private Map<String, Double> equalityFrequencies;
    private int numThreads;

    public GeneratorConfig(int numPublications, int numSubscriptions,
                           Map<String, Double> fieldFrequencies,
                           Map<String, Double> equalityFrequencies,
                           int numThreads) {
        double freqSum = fieldFrequencies.values().stream().mapToDouble(Double::doubleValue).sum();
        if (freqSum < 1.0) {
            throw new IllegalArgumentException(String.format(
                    "Sum of field frequencies is %.2f (%.0f%%). Must be >= 1.0 (100%%) " +
                    "to guarantee no empty subscriptions.",
                    freqSum, freqSum * 100));
        }
        this.numPublications = numPublications;
        this.numSubscriptions = numSubscriptions;
        this.fieldFrequencies = fieldFrequencies;
        this.equalityFrequencies = equalityFrequencies;
        this.numThreads = numThreads;
    }

    public int getNumPublications() { return numPublications; }
    public int getNumSubscriptions() { return numSubscriptions; }
    public Map<String, Double> getFieldFrequencies() { return fieldFrequencies; }
    public Map<String, Double> getEqualityFrequencies() { return equalityFrequencies; }
    public int getNumThreads() { return numThreads; }

    @Override
    public String toString() {
        return String.format("Config{pubs=%d, subs=%d, threads=%d, fieldFreqs=%s, eqFreqs=%s}",
                numPublications, numSubscriptions, numThreads, fieldFrequencies, equalityFrequencies);
    }

    // Builder for convenience
    public static class Builder {
        private int numPublications = 1000;
        private int numSubscriptions = 1000;
        private Map<String, Double> fieldFrequencies = new HashMap<>();
        private Map<String, Double> equalityFrequencies = new HashMap<>();
        private int numThreads = 1;

        public Builder numPublications(int n) { this.numPublications = n; return this; }
        public Builder numSubscriptions(int n) { this.numSubscriptions = n; return this; }
        public Builder fieldFrequency(String field, double freq) { fieldFrequencies.put(field, freq); return this; }
        public Builder equalityFrequency(String field, double freq) { equalityFrequencies.put(field, freq); return this; }
        public Builder numThreads(int n) { this.numThreads = n; return this; }

        public GeneratorConfig build() {
            return new GeneratorConfig(numPublications, numSubscriptions,
                    fieldFrequencies, equalityFrequencies, numThreads);
        }
    }
}
