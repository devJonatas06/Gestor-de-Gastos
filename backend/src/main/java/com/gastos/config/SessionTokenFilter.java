package com.gastos.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/** Exige o token da execução em toda rota da API (research.md R-12). */
public class SessionTokenFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Session-Token";
    private static final String BODY = """
            {"title":"Unauthorized","status":401,"detail":"Acesso não autorizado.","code":"UNAUTHORIZED"}""";

    private final byte[] token;

    public SessionTokenFilter(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("GASTOS_SESSION_TOKEN não definido");
        }
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String received = request.getHeader(HEADER);
        if (received != null && MessageDigest.isEqual(token, received.getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(BODY);
    }
}
