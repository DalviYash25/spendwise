package com.spendwise.common;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Generates a server-side correlation trace ID per HTTP request, attaches it
 * to MDC for safe log correlation, and returns it via {@code X-Trace-Id}.
 * Always generated server-side to prevent log-injection via client headers.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_KEY = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        MDC.put(TRACE_ID_KEY, traceId);
        request.setAttribute(TRACE_ID_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TRACE_ID_KEY);
        }
    }

    public static String currentTraceId(HttpServletRequest request) {
        String mdc = MDC.get(TRACE_ID_KEY);
        if (mdc != null && !mdc.isBlank()) {
            return mdc;
        }
        Object attr = request != null ? request.getAttribute(TRACE_ID_KEY) : null;
        return attr instanceof String s && !s.isBlank() ? s : UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
