package itmo.is.lab1.service;

import itmo.is.lab1.service.storage.ImportFileStorage;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class ImportRecovery {

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private ImportFileStorage fileStorage;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void cleanup(long operationId) {
        historyService.lockAbortedWithFile(operationId).ifPresent(operation -> {
            fileStorage.delete(operation.getFileKey());
            operation.clearAbortedFile();
        });
    }
}
