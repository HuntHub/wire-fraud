# Tenant authorization from identity

Status: **done**

## Goal

Cognito callers cannot spoof an arbitrary `X-Tenant-Id`. Allowed tenants come from identity (Cognito groups). `X-Tenant-Id` is only a **selection among allowed tenants**.

## Design

- Cognito groups: `tenant_northstar`, `tenant_harbor` (membership = allow-list).
- `desk-operator` in both groups (demo switcher still works).
- `CognitoJwtClaimsParser.tryAllowedTenants(authorization)`.
- `RequestIdentityResolver`: if Cognito JWT present, resolve tenant as requested header ∩ allow-list (or sole allow-list member); reject otherwise. Local (no Cognito JWT) keeps required `X-Tenant-Id`.
- Persona headers may still select demo actor after Cognito login (existing desk behavior).

## Non-goals

Per-customer User Pools, removing persona headers, migrating custom attribute schema on the existing pool.
