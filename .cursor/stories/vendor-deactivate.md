# Vendor soft-deactivate + UI v2

Status: **done**

## Goal

Finance roles can deactivate tenant vendors so they leave list/picker; `findVendor` still resolves for in-flight scoring/callback. Frontend vendors slice renamed to `v2`.

## Non-goals

Hard delete, vendor list GSI (scan remains fine at demo scale), reactivate API (update can restore later if needed).
