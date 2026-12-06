package com.wireapproval.platform.identity;

import java.util.Optional;

/**
 * Attaches Cognito user-pool groups after invite redeem.
 * Local profile is a no-op; AWS uses AdminAddUserToGroup.
 */
public interface CognitoGroupAssigner {
    void ensureGroups(String username, String tenantId, String role);

    Optional<String> findEmail(String username);
}
