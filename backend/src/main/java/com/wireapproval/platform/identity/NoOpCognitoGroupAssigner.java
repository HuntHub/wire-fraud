package com.wireapproval.platform.identity;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Profile("local")
public class NoOpCognitoGroupAssigner implements CognitoGroupAssigner {
    @Override
    public void ensureGroups(String username, String tenantId, String role) {
        // Local desk has no Cognito user pool; invite verify still runs.
    }

    @Override
    public Optional<String> findEmail(String username) {
        return Optional.empty();
    }
}
