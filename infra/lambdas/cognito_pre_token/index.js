/**
 * Cognito Pre Token Generation V2 — assign desk groups for Google federated users.
 * Native Cognito demo users keep their real group memberships (no override).
 */
exports.handler = async (event) => {
  const attrs = event.request?.userAttributes ?? {};
  const identities = attrs.identities ?? "";
  const userName = event.userName ?? "";
  const isGoogle =
    userName.startsWith("Google_") ||
    identities.includes('"providerName":"Google"') ||
    identities.includes('"providerName": "Google"');

  if (!isGoogle) {
    return event;
  }

  const role = (process.env.GOOGLE_SSO_ROLE || "CONTROLLER").trim().toUpperCase();
  const tenants = (process.env.GOOGLE_SSO_TENANTS || "northstar,harbor")
    .split(",")
    .map((part) => part.trim())
    .filter((part) => part.length > 0);

  const groups = [...tenants.map((tenant) => `tenant_${tenant}`), `role_${role}`];

  event.response = {
    claimsAndScopeOverrideDetails: {
      groupOverrideDetails: {
        groupsToOverride: groups,
      },
    },
  };
  return event;
};
