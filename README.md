# EBS Homework 1 – Publication & Subscription Generator

Generates random balanced sets of publications and subscriptions with exact, configurable distributions.

## Build & Run

```bash
mvn package -DskipTests
java -jar target/ebs-homework1.jar
```

Output files are written to `output/publications.txt` and `output/subscriptions.txt`.

## Configuration

All parameters are set in `Main.java`:

| Parameter | Description |
|-----------|-------------|
| `numPublications` | Total number of publications to generate |
| `numSubscriptions` | Total number of subscriptions to generate |
| `fieldFreqs` | Map of field → fraction `[0,1]` of subscriptions that must contain this field |
| `eqFreqs` | Map of field → fraction `[0,1]` of conditions for that field that must use `=` |

Example defaults:
```java
int numPublications  = 10_000;
int numSubscriptions = 10_000;

Map<String, Double> fieldFreqs = Map.of(
    "company",   0.9,   // exactly 9000 / 10000 subscriptions contain company
    "value",     0.7,
    "drop",      0.4,
    "variation", 0.5,
    "date",      0.3
);

Map<String, Double> eqFreqs = Map.of(
    "company",   0.8,   // exactly 80% of company conditions use "="
    "value",     0.2,
    "drop",      0.1,
    "variation", 0.1,
    "date",      0.5
);
```

## Output Format

**Publication** (fixed fields: company, value, drop, variation, date):
```
{(company,Google);(value,64.12);(drop,2.40);(variation,0.8841);(date,2025-09-25)}
```

**Subscription** (variable fields, operators: `=`, `>=`, `<`):
```
{(company,=,Google);(value,>=,90.00);(variation,<,0.8000)}
```

## Algorithm – Exact Distribution (no random per-subscription dice rolls)

The naive approach — for each subscription, include field F with probability `freq[F]` — gives only approximate frequencies. With N=100 and freq=0.9 you might get 91 or 88 instead of exactly 90.

Instead, a **slot-assignment** algorithm is used:

1. Compute `exactCount = round(N * freq[F])` for each field F.
2. Shuffle the N subscription indices and assign the first `exactCount` to field F.
3. Any subscription that ended up with zero fields is fixed by **swapping**: a field is moved from a multi-field subscription to the empty one, keeping every field's count unchanged.
4. For equality operators: compute `eqCount = round(exactCount * eq[F])`, shuffle the assigned indices, and mark the first `eqCount` as `=`, the rest as `>=` or `<` randomly.

This guarantees counts like `9000 / 9000 [OK]` every time.

## Parallelization

For subscriptions, parallelism is split into two phases:
- **Phase 1 (sequential):** `SubscriptionGenerator.computePlan()` runs once on the full N to produce the globally exact field/operator plan.
- **Phase 2 (parallel):** Threads only generate random string values for their slice of the plan — no coordination needed, no rounding per chunk.

For publications, each thread independently generates its chunk (publications have no cross-subscription constraints).

### Performance Results

Measured on: Intel Core i5-8250U (4 cores / 8 threads), 8 GB RAM, Ubuntu 22.04
Message count: 10 000 publications + 10 000 subscriptions

| Threads | Time (ms) | Speedup |
|---------|-----------|---------|
| 1       | 159       | 1.00×   |
| 2       | 64        | 2.48×   |
| 4       | 64        | 2.48×   |
| 8       | 48        | 3.31×   |

Good scaling up to 8 threads. The sequential plan computation (Phase 1) is a fixed overhead that limits max speedup at very high thread counts.
