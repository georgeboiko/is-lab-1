package itmo.is.lab1.persistence.cache;

import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

@Interceptor
@LogCacheStatistics
@Priority(Interceptor.Priority.APPLICATION)
public class CacheStatisticsInterceptor {

    private static final Logger LOG = Logger.getLogger("itmo.is.lab1.persistence.cache.statistics");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSXXX")
            .withZone(ZoneOffset.ofHours(3));

    @AroundInvoke
    public Object logCacheStatistics(InvocationContext context) throws Exception {
        if (!LOG.isLoggable(Level.INFO)) {
            return context.proceed();
        }

        CacheStatistics statistics = CacheStatistics.open();
        try (statistics) {
            return context.proceed();
        } finally {
            if (statistics.hits() + statistics.misses() > 0) {
                Method method = context.getMethod();
                String operation = method.getDeclaringClass().getSimpleName() + "." + method.getName();
                LOG.log(Level.INFO, "L2 cache {0} hits={1} misses={2} totalHits={3} totalMisses={4} time={5}",
                        new Object[]{operation, statistics.hits(), statistics.misses(),
                                CacheStatistics.totalHits(), CacheStatistics.totalMisses(),
                                LOG_TIME.format(Instant.now())});
            }
        }
    }
}
