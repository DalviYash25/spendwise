package com.spendwise.config;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.session.ConcurrentSessionFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.spendwise.common.ApiErrorWriter;
import com.spendwise.demo.DemoExpirationFilter;
import com.spendwise.demo.DemoProperties;
import com.spendwise.demo.DemoService;
import com.spendwise.security.AuthSessionHelper;
import com.spendwise.security.SecurityProperties;

import tools.jackson.databind.ObjectMapper;

/**
 * Central Spring Security 7 configuration for SpendWise.
 *
 * <p>Uses stateful HttpOnly session cookies ({@code SPENDWISE_SESSION}),
 * Spring Security's SPA CSRF protection ({@code XSRF-TOKEN} / {@code X-XSRF-TOKEN}),
 * BCrypt adaptive password hashing, strict default-deny authorization, and
 * hardened security response headers.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({ SecurityProperties.class, DemoProperties.class })
public class SecurityConfig {

    public static final String CSRF_COOKIE_NAME = "XSRF-TOKEN";
    public static final String CSRF_HEADER_NAME = "X-XSRF-TOKEN";

    @Bean
    public ApiErrorWriter apiErrorWriter(ObjectMapper objectMapper) {
        return new ApiErrorWriter(objectMapper);
    }

    @Bean
    public PasswordEncoder passwordEncoder(SecurityProperties securityProperties) {
        return new BCryptPasswordEncoder(securityProperties.getBcryptStrength());
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(SecurityProperties securityProperties) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieName(CSRF_COOKIE_NAME);
        repository.setHeaderName(CSRF_HEADER_NAME);
        repository.setCookieCustomizer(cookie -> cookie
            .path("/")
            .sameSite("Lax")
            .secure(securityProperties.isCookieSecure())
        );
        return repository;
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public CsrfTokenRequestHandler csrfTokenAttributeHandler() {
        return new XorCsrfTokenRequestAttributeHandler();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(
        CookieCsrfTokenRepository csrfTokenRepository,
        CsrfTokenRequestHandler csrfTokenAttributeHandler,
        SessionRegistry sessionRegistry
    ) {
        // Mirrors Spring Security's CsrfAuthenticationStrategy lifecycle:
        // replaces the CSRF token cookie (single Set-Cookie header, avoiding an
        // empty Max-Age=0 cookie preceding the fresh token) AND updates the
        // request CsrfToken attributes via XorCsrfTokenRequestAttributeHandler so
        // downstream handlers/filters never observe a stale token attribute.
        SessionAuthenticationStrategy csrfRotationStrategy = (authentication, request, response) -> {
            CsrfToken rotatedToken = csrfTokenRepository.generateToken(request);
            csrfTokenRepository.saveToken(rotatedToken, request, response);
            csrfTokenAttributeHandler.handle(request, response, () -> rotatedToken);
        };
        return new CompositeSessionAuthenticationStrategy(List.of(
            new ChangeSessionIdAuthenticationStrategy(),
            csrfRotationStrategy,
            new RegisterSessionAuthenticationStrategy(sessionRegistry)
        ));
    }

    @Bean
    public AuthenticationManager authenticationManager(
        ObjectProvider<UserDetailsService> userDetailsServiceProvider,
        PasswordEncoder passwordEncoder
    ) {
        UserDetailsService userDetailsService = userDetailsServiceProvider.getIfAvailable(
            () -> username -> {
                throw new UsernameNotFoundException("Invalid email or password.");
            }
        );
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setHideUserNotFoundExceptions(true);
        return new ProviderManager(provider);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        SecurityProperties securityProperties,
        CookieCsrfTokenRepository csrfTokenRepository,
        SecurityContextRepository securityContextRepository,
        SessionAuthenticationStrategy sessionAuthenticationStrategy,
        SessionRegistry sessionRegistry,
        ApiErrorWriter apiErrorWriter,
        ObjectProvider<DemoService> demoServiceProvider,
        ObjectProvider<AuthSessionHelper> authSessionHelperProvider
    ) throws Exception {
        List<String> allowedOrigins = securityProperties.getCors().getAllowedOrigins()
            .stream()
            .filter(origin -> origin != null && !origin.isBlank())
            .map(String::trim)
            .toList();

        SessionInformationExpiredStrategy expiredStrategy = event -> {
            event.getRequest().getSession(false);
            apiErrorWriter.write(
                event.getRequest(),
                event.getResponse(),
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "Your session has expired. Please sign in again."
            );
        };

        http
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
            .sessionManagement(sm -> sm
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .sessionFixation(sf -> sf.changeSessionId())
                .sessionAuthenticationStrategy(sessionAuthenticationStrategy)
            )
            .csrf(csrf -> csrf
                .spa()
                .csrfTokenRepository(csrfTokenRepository)
            )
            .cors(cors -> {
                if (allowedOrigins.isEmpty()) {
                    cors.disable();
                } else {
                    cors.configurationSource(strictCorsConfigurationSource(allowedOrigins));
                }
            })
            .headers(headers -> headers
                .contentTypeOptions(Customizer.withDefaults())
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"
                ))
                .permissionsPolicyHeader(pp -> pp.policy("camera=(), microphone=(), geolocation=(), payment=()"))
                .cacheControl(Customizer.withDefaults())
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> apiErrorWriter.write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHENTICATED",
                    "Authentication is required to access this resource."
                ))
                .accessDeniedHandler((request, response, accessDeniedException) -> apiErrorWriter.write(
                    request,
                    response,
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "Access denied. Request may be missing a valid CSRF token or required permissions."
                ))
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/demo").permitAll()
                // Phase 2 dev-only smoke endpoint: controller bean only exists under @Profile("dev & !prod")
                // AND spendwise.dev.status-endpoint.enabled=true (otherwise returns 404 Not Found).
                .requestMatchers(HttpMethod.GET, "/api/dev/status").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(
                new ConcurrentSessionFilter(sessionRegistry, expiredStrategy),
                org.springframework.security.web.session.SessionManagementFilter.class
            );

        DemoService demoService = demoServiceProvider.getIfAvailable();
        AuthSessionHelper authSessionHelper = authSessionHelperProvider.getIfAvailable();
        if (demoService != null && authSessionHelper != null) {
            http.addFilterAfter(
                new DemoExpirationFilter(demoService, authSessionHelper, apiErrorWriter),
                org.springframework.security.web.session.SessionManagementFilter.class
            );
        }

        return http.build();
    }

    private CorsConfigurationSource strictCorsConfigurationSource(List<String> allowedOrigins) {
        for (String origin : allowedOrigins) {
            if ("*".equals(origin) || origin.contains("*")) {
                throw new IllegalStateException(
                    "Wildcard CORS origins are forbidden when credentials are enabled."
                );
            }
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "Accept", CSRF_HEADER_NAME));
        config.setExposedHeaders(List.of("X-Trace-Id"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
