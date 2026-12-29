package com.spendwise.security;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Coordinates session-based authentication persistence, session fixation
 * rotation, CSRF token refresh, and single-instance session revocation.
 *
 * <p><strong>Limitation:</strong> {@link SessionRegistry} tracks active
 * sessions inside local JVM memory. For horizontally scaled production
 * deployments, migrate session storage and revocation to Spring Session
 * backed by Redis or JDBC.
 */
@Component
public class AuthSessionHelper {

    private final SecurityContextHolderStrategy contextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final CookieCsrfTokenRepository csrfTokenRepository;
    private final CsrfTokenRequestHandler csrfTokenAttributeHandler;
    private final SessionRegistry sessionRegistry;
    private final SecurityProperties securityProperties;

    public AuthSessionHelper(
        SessionAuthenticationStrategy sessionAuthenticationStrategy,
        SecurityContextRepository securityContextRepository,
        CookieCsrfTokenRepository csrfTokenRepository,
        CsrfTokenRequestHandler csrfTokenAttributeHandler,
        SessionRegistry sessionRegistry,
        SecurityProperties securityProperties
    ) {
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.csrfTokenAttributeHandler = csrfTokenAttributeHandler;
        this.sessionRegistry = sessionRegistry;
        this.securityProperties = securityProperties;
        this.logoutHandler.setInvalidateHttpSession(true);
        this.logoutHandler.setClearAuthentication(true);
    }

    /**
     * Completes session-based login or post-registration authentication:
     * invokes the configured {@link SessionAuthenticationStrategy} (session ID
     * rotation, CSRF rotation, session registry registration), persists the
     * {@link SecurityContext} through {@link SecurityContextRepository}, and
     * writes a fresh {@code XSRF-TOKEN} cookie for the SPA.
     */
    public void establishAuthenticatedSession(
        Authentication authentication,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        // Ensure a session exists before invoking ChangeSessionIdAuthenticationStrategy.
        // The configured SessionAuthenticationStrategy also rotates the CSRF token cookie
        // once (single Set-Cookie header) and registers the session in SessionRegistry.
        request.getSession(true);
        sessionAuthenticationStrategy.onAuthentication(authentication, request, response);

        SecurityContext context = contextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    /**
     * Invalidates the current HTTP session, clears the {@link SecurityContext},
     * expires the {@code SPENDWISE_SESSION} cookie, removes the session from
     * {@link SessionRegistry}, and issues a fresh {@code XSRF-TOKEN} cookie.
     */
    public void invalidateSession(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) {
        var session = request.getSession(false);
        if (session != null) {
            sessionRegistry.removeSessionInformation(session.getId());
        }
        logoutHandler.logout(request, response, authentication);
        SessionCookieHelper.clearSessionCookie(response, securityProperties.isCookieSecure());
        refreshCsrfToken(request, response);
    }

    /**
     * Expires all tracked sessions for the given principal (single-instance)
     * and invalidates the current request session.
     */
    public void revokeAllSessionsAndLogout(
        CustomUserDetails principal,
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) {
        List<SessionInformation> sessions = sessionRegistry.getAllSessions(principal, false);
        for (SessionInformation info : sessions) {
            info.expireNow();
        }
        invalidateSession(request, response, authentication);
    }

    public CsrfToken refreshCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken freshToken = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(freshToken, request, response);
        csrfTokenAttributeHandler.handle(request, response, () -> freshToken);
        return freshToken;
    }
}
