package com.wireapproval.platform.identity;

import com.wireapproval.shared.error.UnauthorizedException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminAddUserToGroupRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException;

import java.util.Optional;

@Component
@Profile("!local")
public class AwsCognitoGroupAssigner implements CognitoGroupAssigner {
    private final CognitoIdentityProviderClient cognito;
    private final String userPoolId;

    public AwsCognitoGroupAssigner() {
        this.cognito = CognitoIdentityProviderClient.create();
        this.userPoolId = requiredEnv("COGNITO_USER_POOL_ID");
    }

    @Override
    public void ensureGroups(String username, String tenantId, String role) {
        add(username, "tenant_" + tenantId);
        add(username, "role_" + role);
    }

    @Override
    public Optional<String> findEmail(String username) {
        try {
            return cognito.adminGetUser(AdminGetUserRequest.builder()
                            .userPoolId(userPoolId)
                            .username(username)
                            .build())
                    .userAttributes()
                    .stream()
                    .filter(attr -> "email".equals(attr.name()))
                    .map(AttributeType::value)
                    .filter(value -> value != null && !value.isBlank())
                    .findFirst();
        } catch (CognitoIdentityProviderException ex) {
            return Optional.empty();
        }
    }

    private void add(String username, String groupName) {
        try {
            cognito.adminAddUserToGroup(AdminAddUserToGroupRequest.builder()
                    .userPoolId(userPoolId)
                    .username(username)
                    .groupName(groupName)
                    .build());
        } catch (CognitoIdentityProviderException ex) {
            throw new UnauthorizedException("Could not attach Cognito group " + groupName + ": " + ex.getMessage());
        }
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required outside local profile.");
        }
        return value;
    }
}
