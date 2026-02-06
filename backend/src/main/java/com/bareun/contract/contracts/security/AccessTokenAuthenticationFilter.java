package com.bareun.contract.contracts.security;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.repository.SseTokenRepository;
import com.bareun.contract.progress.repository.AiCallbackTokenRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccessTokenAuthenticationFilter extends OncePerRequestFilter {

    private final RedisContractTokenRepository tokenRepository;
    private final SseTokenRepository sseTokenRepository;
    private final AiCallbackTokenRepository aiCallbackTokenRepository;
    private final RequestMatcher protectedMatcher;
    private final RequestMatcher progressMatcher;
    private final RequestMatcher aiProgressMatcher;
    private final String sseCookieName;

    public AccessTokenAuthenticationFilter(RedisContractTokenRepository tokenRepository,
                                           RequestMatcher protectedMatcher,
                                           RequestMatcher progressMatcher,
                                           RequestMatcher aiProgressMatcher,
                                           SseTokenRepository sseTokenRepository,
                                           AiCallbackTokenRepository aiCallbackTokenRepository,
                                           String sseCookieName) {
        this.tokenRepository = tokenRepository;
        this.protectedMatcher = protectedMatcher;
        this.progressMatcher = progressMatcher;
        this.aiProgressMatcher = aiProgressMatcher;
        this.sseTokenRepository = sseTokenRepository;
        this.aiCallbackTokenRepository = aiCallbackTokenRepository;
        this.sseCookieName = sseCookieName;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !protectedMatcher.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        UUID tokenContractId;
        if (progressMatcher.matches(request) && "GET".equalsIgnoreCase(request.getMethod())) {
            String sseToken = extractCookie(request, sseCookieName);
            if (sseToken == null || sseToken.isBlank()) {
                writeError(response, ResultCode.TOKEN_MISSING);
                return;
            }
            tokenContractId = sseTokenRepository.findContractIdByToken(sseToken);
            if (tokenContractId == null) {
                writeError(response, ResultCode.TOKEN_INVALID);
                return;
            }
        } else if (aiProgressMatcher.matches(request) && "POST".equalsIgnoreCase(request.getMethod())) {
            String aiToken = request.getHeader("X-AI-TOKEN");
            if (aiToken != null && !aiToken.isBlank()) {
                tokenContractId = aiCallbackTokenRepository.findContractIdByToken(aiToken);
                if (tokenContractId == null) {
                    writeError(response, ResultCode.TOKEN_INVALID);
                    return;
                }
            } else {
                String accessToken = request.getHeader("X-ACCESS-TOKEN");
                if (accessToken == null || accessToken.isBlank()) {
                    writeError(response, ResultCode.TOKEN_MISSING);
                    return;
                }

                tokenContractId = tokenRepository.findContractIdByToken(accessToken);
                if (tokenContractId == null) {
                    writeError(response, ResultCode.TOKEN_INVALID);
                    return;
                }
            }
        } else {
            String accessToken = request.getHeader("X-ACCESS-TOKEN");
            if (accessToken == null || accessToken.isBlank()) {
                writeError(response, ResultCode.TOKEN_MISSING);
                return;
            }

            tokenContractId = tokenRepository.findContractIdByToken(accessToken);
            if (tokenContractId == null) {
                writeError(response, ResultCode.TOKEN_INVALID);
                return;
            }
        }

        var auth = new UsernamePasswordAuthenticationToken(
                tokenContractId,
                null,
                List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(auth);
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, ResultCode resultCode) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(resultCode.getStatus().value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        String body = String.format(
                "{\"statusCode\":%d,\"message\":\"%s\"}",
                resultCode.getCode(),
                resultCode.getMessage().replace("\"", "\\\"")
        );
        response.getWriter().write(body);
    }

    private String extractCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }
        for (var c : request.getCookies()) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
