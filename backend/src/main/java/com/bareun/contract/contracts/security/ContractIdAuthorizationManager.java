package com.bareun.contract.contracts.security;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.PathMatcher;

import java.util.UUID;
import java.util.function.Supplier;

public class ContractIdAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private static final PathMatcher PATH_MATCHER = new AntPathMatcher();
    // contractId가 포함된 API 경로 패턴
    private static final String PATTERN = "/api/contracts/{contractId}/**";

    @Override
    public AuthorizationDecision check(Supplier<Authentication> authentication,
                                       RequestAuthorizationContext context) {
        Authentication auth = authentication.get();

        // 인증 정보가 없으면 거부 → Security 401/403
        if (auth == null || !auth.isAuthenticated() || auth.getPrincipal() == null) {
            return new AuthorizationDecision(false);
        }

        String uri = context.getRequest().getRequestURI();
        if (!PATH_MATCHER.match(PATTERN, uri)) {
            return new AuthorizationDecision(false);
        }

        String contractIdStr = PATH_MATCHER
            .extractUriTemplateVariables(PATTERN, uri)
            .get("contractId");
        if (contractIdStr == null) {
            return new AuthorizationDecision(false);
        }

        // 토큰의 contractId와 경로의 contractId 일치 여부 확인
        UUID tokenContractId;
        Object principal = auth.getPrincipal();
        try {
            tokenContractId = (principal instanceof UUID u) ? u : UUID.fromString(principal.toString());
        } catch (Exception e) {
            return new AuthorizationDecision(false);
        }

        UUID pathContractId;
        try {
            pathContractId = UUID.fromString(contractIdStr);
        } catch (IllegalArgumentException e) {
            return new AuthorizationDecision(false);
        }

        return new AuthorizationDecision(tokenContractId.equals(pathContractId));
    }
}
