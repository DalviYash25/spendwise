package com.spendwise.security;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Helper to expire the HttpOnly session cookie consistently on logout and
 * password change.
 */
public final class SessionCookieHelper {

    public static final String SESSION_COOKIE_NAME = "SPENDWISE_SESSION";

    private SessionCookieHelper() {
    }

    public static void clearSessionCookie(HttpServletResponse response, boolean secure) {
        ResponseCookie expired = ResponseCookie.from(SESSION_COOKIE_NAME, "")
            .path("/")
            .httpOnly(true)
            .sameSite("Lax")
            .secure(secure)
            .maxAge(0)
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
    }
}
