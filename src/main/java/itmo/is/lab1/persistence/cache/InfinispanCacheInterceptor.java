package itmo.is.lab1.persistence.cache;

import java.util.Map;
import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.internal.identitymaps.CacheKey;
import org.eclipse.persistence.internal.identitymaps.IdentityMap;
import org.eclipse.persistence.internal.sessions.AbstractSession;
import org.eclipse.persistence.sessions.interceptors.CacheInterceptor;
import org.eclipse.persistence.sessions.interceptors.CacheKeyInterceptor;

public final class InfinispanCacheInterceptor extends CacheInterceptor {
    public InfinispanCacheInterceptor(IdentityMap targetIdentityMap, AbstractSession interceptedSession) {
        super(targetIdentityMap, interceptedSession);
    }

    @Override
    public CacheKey getCacheKey(Object primaryKey, boolean forMerge) {
        CacheKey key = super.getCacheKey(primaryKey, forMerge);
        if (!forMerge && targetIdentityMap instanceof InfinispanIdentityMap identityMap
                && identityMap.isInfinispanBacked()) {
            boolean hit = key != null && key.getObject() != null
                    && !getDescriptor().getCacheInvalidationPolicy().isInvalidated(key);
            CacheStatistics.record(hit);
        }
        return key;
    }

    @Override
    public Object clone() {
        return new InfinispanCacheInterceptor((IdentityMap) targetIdentityMap.clone(), interceptedSession);
    }

    @Override
    protected CacheKeyInterceptor createCacheKeyInterceptor(CacheKey key) {
        return key == null ? null : new CacheKeyInterceptor(key);
    }

    @Override
    public void release() {
        targetIdentityMap.release();
    }

    @Override
    public Map<Object, Object> getAllFromIdentityMapWithEntityPK(
            Object[] primaryKeys, ClassDescriptor descriptor, AbstractSession session) {
        return targetIdentityMap.getAllFromIdentityMapWithEntityPK(primaryKeys, descriptor, session);
    }

    @Override
    public Map<Object, CacheKey> getAllCacheKeysFromIdentityMapWithEntityPK(
            Object[] primaryKeys, ClassDescriptor descriptor, AbstractSession session) {
        return targetIdentityMap.getAllCacheKeysFromIdentityMapWithEntityPK(primaryKeys, descriptor, session);
    }
}
