# Vendor master CRUD

Status: **done**

## Goal

Operators create/update tenant-scoped vendor masters from the desk (not seed-only).

## Design

- `POST /api/v2/vendors` create; `PUT /api/v2/vendors/{vendorId}` update.
- TenantScope isolation; never return `verifiedAccountHash`.
- Accept account number on write → store hash + demo/masked display field.
- RBAC: `FINANCE_MANAGER` or `CONTROLLER` (or SUBMITTER if simpler for demo—prefer FINANCE_MANAGER+CONTROLLER).
- Desk Vendors UI: create/edit forms; list refresh.
- Keep seed for demos; CRUD is additive on `vendors/v2` (compatible—no new transfers lane).

## Non-goals

Delete/deactivate, KYC workflow, exposing hashes, Cognito-per-tenant IdP.
