package com.wireapproval.platform.persistence;

import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.shared.error.NotFoundException;

final class TenantIsolation {
    private TenantIsolation() {
    }

    static String idempotencyStorageKey(String clientKey) {
        return TenantScope.current()
                .map(tenant -> "IDEMPOTENCY#" + tenant + "#" + clientKey)
                .orElse("IDEMPOTENCY#" + clientKey);
    }

    static String transfersGsiPartitionKey(String tenantId) {
        return "TENANT#" + tenantId + "#TRANSFERS";
    }

    static void assertTenantReadable(String transferId, String storedTenantId) {
        TenantScope.current().ifPresent(scope -> {
            if (storedTenantId == null || !scope.equals(storedTenantId)) {
                throw new NotFoundException("Wire " + transferId + " was not found.");
            }
        });
    }
}