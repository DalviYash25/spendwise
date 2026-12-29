package com.spendwise.auth.dto;

public record CsrfTokenResponse(String csrfToken, String headerName) {
}
