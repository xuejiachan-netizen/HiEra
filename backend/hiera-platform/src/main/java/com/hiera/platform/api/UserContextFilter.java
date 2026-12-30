package com.hiera.platform.api;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Simple header-based identity for P1; replaced by full JWT verification in IAM hardening. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class UserContextFilter implements Filter {

    public static final String USER_ID = "X-User-Id";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        String userId = http.getHeader(USER_ID);
        if (userId == null || userId.isBlank()) {
            userId = "guest";
        }
        UserContext.set(userId);
        try {
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }
}
