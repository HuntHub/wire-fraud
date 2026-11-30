---
name: verify-sod-hashchain
description: Formally/property-verify Segregation of Duties and SHA-256 audit hash-chain invariants for wire-approval transfers. Use after SoD, Gate, AuditEvent, HashChainService, or TransferWorkflowService changes, or when /create-formal-verification-skill / maintain-formal-verification-skill applies.
---

# Verify SoD + hash chain

Cheap, repeatable invariant checks agents must re-run on relevant diffs.

## Properties

1. **Segregation of Duties** — submitter cannot resolve any gate on their wire; one actor cannot resolve two gates; caller role must match `gate.requiredRole`.
2. **Hash chain** — every `AuditEvent` links via `SHA256(prev|transferId|eventType|actorId|newStatus|timestamp)` from `GENESIS`; `HashChainService.verify` returns true for chronological events and false when a link is broken.

## Covered code (sync)

- `backend/src/main/java/com/wireapproval/features/transfers/v1/SegregationOfDuties.java`
- `backend/src/main/java/com/wireapproval/features/transfers/v2/SegregationOfDuties.java` (clone; same rules)
- `backend/src/main/java/com/wireapproval/shared/crypto/HashChainService.java`
- Property tests: `WireDomainPropertiesTest`, `SegregationOfDutiesTest`
- Integration: `TransfersV1IntegrationTest` (callback + parallel + `hashChainValid` + no `taskToken`)

Last confirmed sync: run `./scripts/verify-sod-hashchain` after pulling; update this line's intent when the covered files change intentionally.

## Command

```bash
./scripts/verify-sod-hashchain
```

This runs focused Maven surefire tests (unit + jqwik properties + local integration SoD/hash assertions). Exit non-zero on any failure.

## Interpreting failure

- SoD failure → a gate decision path skipped `SegregationOfDuties.check` or eligibility UI drifted from API.
- Hash failure → event append order / hash inputs diverged from `HashChainService.currentHash`.
- Do not weaken the property to make the check pass.

## Broken-variant proof (agent checklist)

Before trusting a green run after editing the skill: temporarily remove the submitter check in `SegregationOfDuties`, re-run, expect FAIL, restore the check, expect PASS.
