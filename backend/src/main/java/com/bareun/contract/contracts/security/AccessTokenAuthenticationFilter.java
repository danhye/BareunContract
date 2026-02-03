package com.bareun.contract.contracts.security;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.bareun.contract.global.response.ResultCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class AccessTokenAuthenticationFilter extends OncePerRequestFilter{

    private final RedisContractTokenRepository tokenRepository;
    private final RequestMatcher protectedMatcher;

    public AccessTokenAuthenticationFilter(RedisContractTokenRepository tokenRepository,
                                           RequestMatcher protectedMatcher) {
        this.tokenRepository = tokenRepository;
        this.protectedMatcher = protectedMatcher;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request){
        // 보호 대상이 아니면 필터를 통과
        return !protectedMatcher.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // 헤더에서 AccessToken 확인
        String accessToken = request.getHeader("X-ACCESS-TOKEN");
        if (accessToken == null || accessToken.isBlank()) {
            writeError(response, ResultCode.TOKEN_MISSING);
            return;
        }

        // Redis에서 토큰 유효성 및 contractId 매핑 확인
        UUID tokenContractId = tokenRepository.findContractIdByToken(accessToken);
        if (tokenContractId == null) {
            writeError(response, ResultCode.TOKEN_INVALID);
            return;
        }

        // 인증 객체 생성
        var auth = new UsernamePasswordAuthenticationToken(
            tokenContractId, // principal
            null, // credentials
            List.of() // authorities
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
       
}
