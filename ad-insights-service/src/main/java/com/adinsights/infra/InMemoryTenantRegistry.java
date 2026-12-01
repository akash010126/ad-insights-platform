package com.adinsights.infra;

import com.adinsights.domain.TenantId;
import com.adinsights.port.TenantRegistry;
import java.util.Map;
import java.util.Optional;

/** Config-file version. Production reads tenants from a database and caches them. */
public class InMemoryTenantRegistry implements TenantRegistry {

    private final Map<String, TenantId> byKeyHash;

    public InMemoryTenantRegistry(Map<String, TenantId> byKeyHash) {
        this.byKeyHash = Map.copyOf(byKeyHash);
    }

    @Override
    public Optional<TenantId> findByApiKeyHash(String sha256Hex) {
        return Optional.ofNullable(byKeyHash.get(sha256Hex));
    }
}
