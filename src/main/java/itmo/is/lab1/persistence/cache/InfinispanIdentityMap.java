package itmo.is.lab1.persistence.cache;

import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.internal.identitymaps.CacheKey;
import org.eclipse.persistence.internal.identitymaps.FullIdentityMap;
import org.eclipse.persistence.internal.sessions.AbstractSession;
import org.infinispan.Cache;
import org.infinispan.manager.DefaultCacheManager;

public final class InfinispanIdentityMap extends FullIdentityMap {
    public InfinispanIdentityMap(int size, ClassDescriptor descriptor, AbstractSession session, boolean isolated) {
        super(size, descriptor, session, isolated);
        if (session.isServerSession() && !isolated) {
            DefaultCacheManager manager = (DefaultCacheManager) session.getProperty(DefaultCacheManager.class.getName());
            setCacheKeys(manager.getCache(descriptor.getJavaClassName()));
        }
    }

    boolean isInfinispanBacked() {
        return getCacheKeys() instanceof Cache<?, ?>;
    }

    @Override
    public CacheKey createCacheKey(Object primaryKey, Object object, Object writeLockValue, long readTime) {
        return new InfinispanCacheKey(primaryKey, object, writeLockValue, readTime, isIsolated);
    }

    private static final class InfinispanCacheKey extends CacheKey {
        private InfinispanCacheKey(Object primaryKey, Object object, Object writeLockValue, long readTime, boolean isolated) {
            super(primaryKey, object, writeLockValue, readTime, isolated);
        }

        @Override
        public boolean equals(CacheKey other) {
            return other != null && super.equals(other);
        }
    }
}
