package com.adinsights.web;

import com.adinsights.domain.TenantId;
import com.adinsights.infra.Hashing;
import com.adinsights.port.TenantRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Finds the tenant from the API key. This is the only place a tenant is decided:
 * controllers never read a tenant from the URL or the body.
 * In production the API gateway (OAuth2 / JWT) does this and the filter only reads the verified claim.
 */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String TENANT_ATTRIBUTE = "adinsights.tenant";

    private final TenantRegistry registry;

    public ApiKeyAuthFilter(TenantRegistry registry) {
        this.registry = registry;
    }

    /** Only /v1/** needs a key. /actuator/health must stay open for the load balancer and Kubernetes probes. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String apiKey = request.getHeader("X-Api-Key");
        Optional<TenantId> tenant = (apiKey == null || apiKey.isBlank())
                ? Optional.empty()
                : registry.findByApiKeyHash(Hashing.sha256Hex(apiKey));

        if (tenant.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/problem+json");
            response.getWriter().write("{\"status\":401,\"detail\":\"Missing or invalid API key\"}");
            return;
        }

        request.setAttribute(TENANT_ATTRIBUTE, tenant.get());
        chain.doFilter(request, response);
    }
}
