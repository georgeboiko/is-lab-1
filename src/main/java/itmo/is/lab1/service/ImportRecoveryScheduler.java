package itmo.is.lab1.service;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import lombok.extern.java.Log;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.logging.Level;

@Log
@Singleton
public class ImportRecoveryScheduler {

    private static final int BATCH_SIZE = 16;
    private static final long PASS_BUDGET_NANOS = Duration.ofSeconds(10).toNanos();

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private ImportRecovery recovery;

    private final int staleSeconds = staleSeconds();
    private long afterId;

    @Schedule(hour = "*", minute = "*", second = "*/15", persistent = false)
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void recover() {
        long start = System.nanoTime();
        OffsetDateTime cutoff = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(staleSeconds);
        List<Long> pending;
        try {
            pending = historyService.findPendingRecovery(cutoff, afterId, BATCH_SIZE);
        } catch (RuntimeException exception) {
            log.warning("Could not read the import recovery queue. Recovery will retry");
            log.log(Level.FINE, "Import recovery queue read failed", exception);
            return;
        }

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
