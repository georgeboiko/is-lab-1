package itmo.is.lab1.persistence.cache;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import jakarta.persistence.Cache;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;

@ApplicationScoped
public class CacheInvalidation {

    @PersistenceUnit(unitName = "lab1")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private Event<Invalidation> invalidations;

    public void evictAllAfterCommit() {
        invalidations.fire(new Invalidation(null, null));
    }

    public void evictAfterCommit(Class<?> entityType, Object id) {
        invalidations.fire(new Invalidation(entityType, id));
    }

    void evict(@Observes(during = TransactionPhase.AFTER_SUCCESS) Invalidation invalidation) {
        Cache cache = entityManagerFactory.getCache();
        if (invalidation.entityType() == null) {
            cache.evictAll();
        } else {
            cache.evict(invalidation.entityType(), invalidation.id());
        }
    }

    record Invalidation(Class<?> entityType, Object id) {
    }
}
