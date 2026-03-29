package com.ebs.generator;

import com.ebs.model.Publication;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates Publication objects with random values from preset sets.
 */
public class PublicationGenerator {

    private static final String[] COMPANIES = {
            "Google", "Apple", "Microsoft", "Amazon", "Meta",
            "Tesla", "Netflix", "Nvidia", "Intel", "IBM"
    };

    private static final String[] DATES = {
            "2025-01-15", "2025-02-03", "2025-03-10", "2025-04-22", "2025-05-07",
            "2025-06-18", "2025-07-30", "2025-08-14", "2025-09-25", "2025-10-05"
    };

    private final Random random;

    public PublicationGenerator(long seed) {
        this.random = new Random(seed);
    }

    public PublicationGenerator() {
        this.random = new Random();
    }

    /**
     * Generate a single publication with random values.
     */
    public Publication generate() {
        String company = COMPANIES[random.nextInt(COMPANIES.length)];
        double value = 10.0 + random.nextDouble() * 990.0;  // 10 - 1000
        double drop = random.nextDouble() * 50.0;            // 0 - 50
        double variation = -1.0 + random.nextDouble() * 2.0; // -1 to 1
        String date = DATES[random.nextInt(DATES.length)];
        return new Publication(company, value, drop, variation, date);
    }

    /**
     * Generate a list of publications.
     */
    public List<Publication> generate(int count) {
        List<Publication> publications = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            publications.add(generate());
        }
        return publications;
    }
}
