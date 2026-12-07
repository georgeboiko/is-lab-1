package itmo.is.lab1.repository;

import itmo.is.lab1.model.ImportOperation;
import itmo.is.lab1.model.ImportStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ImportOperationRepository extends JpaRepository {

    public void persist(ImportOperation operation) {
        entityManager().persist(operation);
        entityManager().flush();
    }

    public Optional<ImportOperation> findForUpdate(long id) {
        return Optional.ofNullable(entityManager().find(ImportOperation.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    public Optional<ImportOperation> findAbortedFileForUpdate(long id) {
        return entityManager().createQuery("""
                        SELECT o FROM ImportOperation o
                        WHERE o.id = :id AND o.status = :failed AND o.fileKey IS NOT NULL
                        """, ImportOperation.class)
                .setParameter("id", id)
                .setParameter("failed", ImportStatus.FAILED)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().findFirst();
    }

    public List<Long> findPendingRecovery(OffsetDateTime cutoff, long afterId, int limit) {
        return entityManager().createQuery("""
                        SELECT o.id FROM ImportOperation o
                        WHERE o.id > :afterId
                          AND ((o.status = :running AND o.createdAt < :cutoff)
                            OR (o.status = :failed AND o.fileKey IS NOT NULL))
                        ORDER BY o.id
                        """, Long.class)
                .setParameter("afterId", afterId)
                .setParameter("running", ImportStatus.RUNNING)
                .setParameter("failed", ImportStatus.FAILED)
                .setParameter("cutoff", cutoff)
                .setMaxResults(limit)
                .getResultList();
    }

    public boolean abortStale(long id, OffsetDateTime cutoff) {
        return entityManager().createNativeQuery("""
                        UPDATE import_operations
                        SET status = 'FAILED', finished_at = CURRENT_TIMESTAMP,
                            error_message = 'Interrupted import was rolled back'
                        WHERE id = (
                            SELECT id FROM import_operations
                            WHERE id = ? AND status = 'RUNNING' AND created_at < ?
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .setParameter(1, id)
                .setParameter(2, cutoff)
                .executeUpdate() != 0;
    }

    public Optional<ImportOperation> findVisibleById(long id, Long ownerId) {
        var query = entityManager().createQuery("""
                        SELECT o FROM ImportOperation o
                        JOIN FETCH o.user
                        WHERE o.id = :id
                        """ + (ownerId == null ? "" : " AND o.user.id = :ownerId"),
                        ImportOperation.class)
                .setParameter("id", id);
        if (ownerId != null) {
            query.setParameter("ownerId", ownerId);
        }
        return query.getResultList().stream().findFirst();
    }

    public List<ImportOperation> findPage(Long ownerId, int offset, int limit) {
        var query = entityManager().createQuery("""
                        SELECT o FROM ImportOperation o
                        JOIN FETCH o.user
                        """ + (ownerId == null ? "" : " WHERE o.user.id = :ownerId")
                        + " ORDER BY o.createdAt DESC, o.id DESC", ImportOperation.class)
                .setFirstResult(offset)
                .setMaxResults(limit);
        if (ownerId != null) {
            query.setParameter("ownerId", ownerId);
        }
        return query.getResultList();
    }

    public long count(Long ownerId) {
        var query = entityManager().createQuery(
                "SELECT COUNT(o) FROM ImportOperation o"
                        + (ownerId == null ? "" : " WHERE o.user.id = :ownerId"), Long.class);
        if (ownerId != null) {
            query.setParameter("ownerId", ownerId);
        }
        return query.getSingleResult();
    }
}
