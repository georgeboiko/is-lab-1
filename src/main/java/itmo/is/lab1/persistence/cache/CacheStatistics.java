package itmo.is.lab1.persistence.cache;

import java.util.concurrent.atomic.LongAdder;

final class CacheStatistics implements AutoCloseable {

    private static final ThreadLocal<CacheStatistics> CURRENT = new ThreadLocal<>();
    private static final LongAdder TOTAL_HITS = new LongAdder();
    private static final LongAdder TOTAL_MISSES = new LongAdder();

    private long hits;
    private long misses;

    static CacheStatistics open() {
        CacheStatistics statistics = new CacheStatistics();
        CURRENT.set(statistics);
        return statistics;
    }

    static void record(boolean hit) {
        (hit ? TOTAL_HITS : TOTAL_MISSES).increment();

        CacheStatistics statistics = CURRENT.get();
        if (statistics == null) {
            return;
        }
        if (hit) {
            statistics.hits++;
        } else {
            statistics.misses++;
        }
    }

    static long totalHits() {
        return TOTAL_HITS.sum();
    }

    static long totalMisses() {
        return TOTAL_MISSES.sum();
    }

    long hits() {
        return hits;
    }

    long misses() {
        return misses;
    }

    @Override
    public void close() {
        CURRENT.remove();
    }
}
