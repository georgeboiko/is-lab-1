package itmo.is.lab1.persistence.cache;

import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

@Interceptor
@LogCacheStatistics
@Priority(Interceptor.Priority.APPLICATION)
public class CacheStatisticsInterceptor {

    private static final Logger LOG = Logger.getLogger("itmo.is.lab1.persistence.cache.statistics");

    @AroundInvoke
    public Object logCacheStatistics(InvocationContext context) throws Exception {
        if (!LOG.isLoggable(Level.INFO)) {
            return context.proceed();
        }

        CacheStatistics statistics = CacheStatistics.open();
        long start = System.nanoTime();
        try (statistics) {
            return context.proceed();
        } finally {
            if (statistics.hits() + statistics.misses() > 0) {
                double durationMs = (System.nanoTime() - start) / 1_000_000.0;
                Method method = context.getMethod();
                String operation = method.getDeclaringClass().getSimpleName() + "." + method.getName();
                LOG.log(Level.INFO, "L2 cache {0} hits={1} misses={2} totalHits={3} totalMisses={4} durationMs={5}",
                        new Object[]{operation, statistics.hits(), statistics.misses(),
                                CacheStatistics.totalHits(), CacheStatistics.totalMisses(),
                                String.format(Locale.ROOT, "%.3f", durationMs)});
            }
        }
    }
}
