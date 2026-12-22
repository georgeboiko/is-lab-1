package itmo.is.lab1.repository;

import itmo.is.lab1.model.UserAccount;
import itmo.is.lab1.model.UserRole;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class AuthRepository extends JpaRepository {

    private static final String CACHE_RETRIEVE_MODE = "jakarta.persistence.cache.retrieveMode";
    private static final String CACHE_STORE_MODE = "jakarta.persistence.cache.storeMode";

    public void persist(UserAccount user) {
        entityManager().persist(user);
        entityManager().flush();
    }

    public Optional<UserAccount> findUserByUsername(String username) {
        return entityManager().createQuery("""
                        SELECT u FROM UserAccount u
                        WHERE u.username = :username
                        """, UserAccount.class)
                .setParameter("username", username)
                .setHint(CACHE_RETRIEVE_MODE, CacheRetrieveMode.BYPASS)
                .setHint(CACHE_STORE_MODE, CacheStoreMode.REFRESH)
                .getResultStream()
                .findFirst();
    }

    public Optional<UserAccount> findUserById(long id) {
        return Optional.ofNullable(entityManager().find(UserAccount.class, id, Map.of(
                CACHE_RETRIEVE_MODE, CacheRetrieveMode.BYPASS,
                CACHE_STORE_MODE, CacheStoreMode.REFRESH)));
    }

    public List<UserAccount> findAllUsers() {
        return entityManager().createQuery(
                        "SELECT u FROM UserAccount u ORDER BY u.id", UserAccount.class)
                .getResultList();
    }

    public long countAdministrators() {
        return entityManager().createQuery(
                        "SELECT COUNT(u) FROM UserAccount u WHERE u.role = :role", Long.class)
                .setParameter("role", UserRole.ADMIN)
                .getSingleResult();
    }
}
