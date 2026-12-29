package com.spendwise.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import com.spendwise.security.SecurityProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityValidatorTest {

    @Configuration
    @EnableConfigurationProperties(SecurityProperties.class)
    static class PropertiesConfig {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(ProductionSecurityValidator.class, PropertiesConfig.class);

    @Test
    void prodProfileFailsClosedWhenServletSessionCookieSecureIsFalse() {
        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "server.servlet.session.cookie.secure=false",
                "spendwise.security.cookie-secure=true"
            )
            .run(ctx -> {
                assertThat(ctx).hasFailed();
                assertThat(ctx.getStartupFailure())
                    .hasRootCauseInstanceOf(IllegalStateException.class)
                    .hasStackTraceContaining("server.servlet.session.cookie.secure=true");
            });
    }

    @Test
    void prodProfileFailsClosedWhenCsrfCookieSecureIsFalse() {
        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "server.servlet.session.cookie.secure=true",
                "spendwise.security.cookie-secure=false"
            )
            .run(ctx -> {
                assertThat(ctx).hasFailed();
                assertThat(ctx.getStartupFailure())
                    .hasRootCauseInstanceOf(IllegalStateException.class)
                    .hasStackTraceContaining("spendwise.security.cookie-secure=true");
            });
    }

    @Test
    void prodProfilePassesWhenBothSecureCookieFlagsAreTrue() {
        runner.withPropertyValues(
                "spring.profiles.active=prod",
                "server.servlet.session.cookie.secure=true",
                "spendwise.security.cookie-secure=true"
            )
            .run(ctx -> assertThat(ctx).hasNotFailed());
    }

    @Test
    void devProfileAllowsHttpInsecureCookiesForLocalDevelopment() {
        runner.withPropertyValues(
                "spring.profiles.active=dev",
                "server.servlet.session.cookie.secure=false",
                "spendwise.security.cookie-secure=false"
            )
            .run(ctx -> {
                assertThat(ctx).hasNotFailed();
                assertThat(ctx.getBeansOfType(ProductionSecurityValidator.class)).isEmpty();
            });
    }

    @Test
    void directValidatorCheckMatchesEnvironmentAndProperties() {
        var mockEnv = new org.springframework.mock.env.MockEnvironment();
        mockEnv.setProperty("server.servlet.session.cookie.secure", "true");
        SecurityProperties props = new SecurityProperties();
        props.setCookieSecure(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, props);
        assertThatCode(validator::afterPropertiesSet).doesNotThrowAnyException();

        props.setCookieSecure(false);
        assertThatThrownBy(validator::afterPropertiesSet)
            .isInstanceOf(IllegalStateException.class);

        Environment envFalse = new org.springframework.mock.env.MockEnvironment()
            .withProperty("server.servlet.session.cookie.secure", "false");
        props.setCookieSecure(true);
        assertThatThrownBy(() -> new ProductionSecurityValidator(envFalse, props).afterPropertiesSet())
            .isInstanceOf(IllegalStateException.class);
    }
}
