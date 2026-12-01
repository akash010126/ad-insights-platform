package com.adinsights.port;

import com.adinsights.domain.TenantId;
import java.util.Optional;

public interface TenantRegistry {
    /** We only keep hashes of API keys, never the key itself. */
    Optional<TenantId> findByApiKeyHash(String sha256Hex);
}
