package com.spendwise.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.spendwise.security.SecurityProperties;

/**
 * Fails closed at application startup when the {@code prod} profile is active
 * and secure cookie attributes are disabled for either the servlet session
 * cookie ({@code SPENDWISE_SESSION}) or the CSRF cookie ({@code XSRF-TOKEN}).
 */
@Component
@Profile("prod")
public class ProductionSecurityValidator implements InitializingBean {

    private final Environment environment;
    private final SecurityProperties securityProperties;

    public ProductionSecurityValidator(Environment environment, SecurityProperties securityProperties) {
        this.environment = environment;
        this.securityProperties = securityProperties;
    }

    @Override
    public void afterPropertiesSet() {
        boolean servletCookieSecure = environment.getProperty(
            "server.servlet.session.cookie.secure",
            Boolean.class,
            Boolean.FALSE
        );
        boolean csrfCookieSecure = securityProperties.isCookieSecure();

        if (!servletCookieSecure) {
            throw new IllegalStateException(
                "Production profile requires server.servlet.session.cookie.secure=true (SESSION_COOKIE_SECURE=true)."
            );
        }
        if (!csrfCookieSecure) {
            throw new IllegalStateException(
                "Production profile requires spendwise.security.cookie-secure=true (SESSION_COOKIE_SECURE=true)."
            );
        }
    }
}
