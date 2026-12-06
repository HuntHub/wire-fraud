/**
 * Cognito Pre Token Generation V2.
 * Desk roles/tenants for federated users come from signed invite redeem (AdminAddUserToGroup),
 * not blanket automapping — random Google SSO must not get a working desk actor.
 */
exports.handler = async (event) => event;
