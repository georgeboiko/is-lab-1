package itmo.is.lab1.repository;

import itmo.is.lab1.persistence.TransactionIsolation;
import itmo.is.lab1.persistence.cache.LogCacheStatistics;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

@LogCacheStatistics
public abstract class JpaRepository {

    @Inject
    private TransactionIsolation transactionIsolation;

    protected EntityManager entityManager() {
        return transactionIsolation.entityManager();
    }
}
