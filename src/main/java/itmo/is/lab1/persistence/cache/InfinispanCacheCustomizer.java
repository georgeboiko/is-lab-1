package itmo.is.lab1.persistence.cache;

import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.sessions.Session;
import org.eclipse.persistence.sessions.SessionCustomizer;
import org.eclipse.persistence.sessions.SessionEvent;
import org.eclipse.persistence.sessions.SessionEventAdapter;
import org.infinispan.commons.dataconversion.MediaType;
import org.infinispan.configuration.cache.CacheMode;
import org.infinispan.configuration.cache.Configuration;
import org.infinispan.configuration.cache.ConfigurationBuilder;
import org.infinispan.configuration.global.GlobalConfigurationBuilder;
import org.infinispan.configuration.global.ShutdownHookBehavior;
import org.infinispan.manager.DefaultCacheManager;

public final class InfinispanCacheCustomizer implements SessionCustomizer {

    @Override
    public void customize(Session session) {
        Configuration configuration = new ConfigurationBuilder()
                .clustering().cacheMode(CacheMode.LOCAL)
                .encoding().mediaType(MediaType.APPLICATION_OBJECT)
                .build();

        var global = new GlobalConfigurationBuilder().nonClusteredDefault()
                .classLoader(InfinispanCacheCustomizer.class.getClassLoader());
        global.shutdown().hookBehavior(ShutdownHookBehavior.DONT_REGISTER);
        DefaultCacheManager manager = new DefaultCacheManager(global.build());
        session.setProperty(DefaultCacheManager.class.getName(), manager);
        session.getEventManager().addListener(new SessionEventAdapter() {
            @Override
            public void postLogout(SessionEvent event) {
                manager.stop();
            }
        });

        for (ClassDescriptor descriptor : session.getDescriptors().values()) {
            if (descriptor.isDescriptorTypeNormal() && !descriptor.isChildDescriptor()) {
                manager.defineConfiguration(descriptor.getJavaClassName(), configuration);
                descriptor.setIdentityMapClass(InfinispanIdentityMap.class);
                descriptor.setCacheInterceptorClass(InfinispanCacheInterceptor.class);
            }
        }
    }
}
