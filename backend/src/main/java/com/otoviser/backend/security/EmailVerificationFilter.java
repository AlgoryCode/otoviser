package com.otoviser.backend.security;

import com.otoviser.backend.auth.service.EmailVerificationGate;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.web.ErrorResponseWriter;
import com.otoviser.backend.user.model.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * A business that has not confirmed its e-mail yet may only use {@code /api/v1/auth/**} (verify, resend, sign out);
 * everything else answers 403 {@code EMAIL_NOT_VERIFIED}, as AlgoryQR's gateway does for merchants.
 */
@RequiredArgsConstructor
public class EmailVerificationFilter extends OncePerRequestFilter {

    private static final String AUTH_PREFIX = "/api/v1/auth/";

    private final EmailVerificationGate gate;
    private final ErrorResponseWriter errorResponseWriter;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null || uri.startsWith(AUTH_PREFIX) || uri.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthUser user
                && user.role() == Role.PROVIDER && gate.isPending(user.id())) {
            errorResponseWriter.write(request, response, ErrorCode.EMAIL_NOT_VERIFIED);
            return;
        }
        chain.doFilter(request, response);
    }
}
