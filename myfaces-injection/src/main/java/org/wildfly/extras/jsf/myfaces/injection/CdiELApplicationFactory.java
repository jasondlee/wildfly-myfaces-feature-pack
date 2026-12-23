/*
 * Copyright 2026 Red Hat, Inc.
 * SPDX-License-Identifier: Apache-2.0
 */
package org.wildfly.extras.jsf.myfaces.injection;

import jakarta.el.CompositeELResolver;
import jakarta.el.ELResolver;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.el.ELAwareBeanManager;
import jakarta.faces.application.Application;
import jakarta.faces.application.ApplicationFactory;
import jakarta.faces.application.ApplicationWrapper;
import jakarta.faces.context.FacesContext;

import org.apache.myfaces.application.ApplicationImpl;
import org.apache.myfaces.cdi.util.CDIUtils;
import org.apache.myfaces.config.RuntimeConfig;
import org.apache.myfaces.config.webparameters.MyfacesConfig;
import org.apache.myfaces.el.DefaultELResolverBuilder;
import org.apache.myfaces.util.lang.Lazy;

/**
 * Adapts the MyFaces 4.1 application to CDI versions that moved EL integration off {@link BeanManager}.
 */
public class CdiELApplicationFactory extends ApplicationFactory {

    private static final boolean HAS_LEGACY_EL_RESOLVER = hasLegacyELResolver();

    private CdiELApplication application;

    /**
     * Wraps the next factory so Faces can continue to configure the original MyFaces application.
     */
    public CdiELApplicationFactory(ApplicationFactory delegate) {
        super(delegate);
    }

    /**
     * Returns the per-application CDI EL adapter when MyFaces cannot use its legacy CDI call.
     */
    @Override
    public synchronized Application getApplication() {
        Application delegate = getWrapped().getApplication();
        if (HAS_LEGACY_EL_RESOLVER || !(delegate instanceof ApplicationImpl)) {
            return delegate;
        }
        if (application == null || application.getWrapped() != delegate) {
            application = new CdiELApplication(delegate);
        }
        return application;
    }

    /**
     * Delegates application replacement and clears the adapter for the previous instance.
     */
    @Override
    public synchronized void setApplication(Application application) {
        getWrapped().setApplication(application);
        this.application = null;
    }

    /**
     * Checks whether MyFaces can use the original CDI EL method supplied by the server.
     */
    private static boolean hasLegacyELResolver() {
        try {
            BeanManager.class.getMethod("getELResolver");
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /**
     * Keeps MyFaces' resolver chain and replaces its CDI EL lookup with the current CDI SPI.
     */
    private static final class CdiELApplication extends ApplicationWrapper {

        private final Lazy<ELResolver> elResolver = new Lazy<>(CdiELApplication::buildELResolver);

        /**
         * Delegates Faces application configuration to the original MyFaces instance.
         */
        private CdiELApplication(Application application) {
            super(application);
        }

        /**
         * Builds the resolver on first use, after Faces has configured the application.
         */
        @Override
        public ELResolver getELResolver() {
            return elResolver.get();
        }

        /**
         * Builds the chain with MyFaces' resolver order and the server's CDI EL resolver.
         */
        private static ELResolver buildELResolver() {
            FacesContext context = FacesContext.getCurrentInstance();
            CompositeELResolver resolver = new CompositeELResolver();
            new DefaultELResolverBuilder(RuntimeConfig.getCurrentInstance(context), MyfacesConfig.getCurrentInstance(context)) {
                /**
                 * Uses the dedicated CDI EL interface available in WildFly Preview.
                 */
                @Override
                protected ELResolver getCDIELResolver(FacesContext context) {
                    return ((ELAwareBeanManager) CDIUtils.getBeanManager(context)).getELResolver();
                }
            }.build(context, resolver);
            return resolver;
        }
    }
}
