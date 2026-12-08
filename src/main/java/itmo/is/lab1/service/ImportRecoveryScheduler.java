package itmo.is.lab1.service;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import lombok.extern.java.Log;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

@Log
@ApplicationScoped
public class ImportRecoveryScheduler {

    private static final int RECOVERY_INTERVAL_SECONDS = 15;
    private static final int BATCH_SIZE = 16;
    private static final long PASS_BUDGET_NANOS = Duration.ofSeconds(10).toNanos();

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private ImportRecovery recovery;

    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService scheduler;

    private final int staleSeconds = staleSeconds();
    private ScheduledFuture<?> recoveryTask;
    private long afterId;

    void start(@Observes @Initialized(ApplicationScoped.class) Object event) {
        recoveryTask = scheduler.scheduleWithFixedDelay(this::recover,
                RECOVERY_INTERVAL_SECONDS, RECOVERY_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    @PreDestroy
    void stop() {
        if (recoveryTask != null) {
            recoveryTask.cancel(false);
        }
    }

    private void recover() {
        try {
            recoverPending();
        } catch (RuntimeException exception) {
            log.warning("Import recovery will retry after a failed pass");
            log.log(Level.FINE, "Import recovery pass failed", exception);
        }
    }

    private void recoverPending() {
        long start = System.nanoTime();
        OffsetDateTime cutoff = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(staleSeconds);
        List<Long> pending = historyService.findPendingRecovery(cutoff, afterId, BATCH_SIZE);

        int attempted = 0;
        int failed = 0;
        for (long operationId : pending) {
            afterId = operationId;
            attempted++;
            try {
                historyService.abortStale(operationId, cutoff);
                recovery.cleanup(operationId);
            } catch (RuntimeException exception) {
                failed++;
                log.log(Level.FINE, "Import recovery will retry operation " + operationId, exception);
            }
            if (System.nanoTime() - start >= PASS_BUDGET_NANOS) {
                break;
            }
        }
        if (attempted == pending.size() && pending.size() < BATCH_SIZE) {
            afterId = 0;
        }
        if (failed > 0) {
            log.warning("Import recovery will retry " + failed + " operation(s)");
        }
    }

    private static int staleSeconds() {
        String value = System.getenv("IMPORT_RECOVERY_STALE_SECONDS");
        int seconds = value == null || value.isBlank() ? 120 : Integer.parseInt(value.strip());
        if (seconds <= 0) {
            throw new IllegalArgumentException("IMPORT_RECOVERY_STALE_SECONDS must be positive");
        }
        return seconds;
    }
}
