package itmo.is.lab1.persistence.cache;

final class CacheStatistics implements AutoCloseable {

    private static final ThreadLocal<CacheStatistics> CURRENT = new ThreadLocal<>();

    private long hits;
    private long misses;

    static CacheStatistics open() {
        CacheStatistics statistics = new CacheStatistics();
        CURRENT.set(statistics);
        return statistics;
    }

    static void record(boolean hit) {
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
