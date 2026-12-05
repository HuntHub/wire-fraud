# Backend Rules (`backend/`)

## Three-Tier Package Topology (Enforced by `ArchitectureBoundariesTest`)
Every class under `com.wireapproval` must reside in one of three tiers:
1. `com.wireapproval.shared..` (`domain`, `crypto`, `error`):
   - Pure JDK 21 records, enums, exceptions, and SHA-256 hash-chain/fingerprint math.
   - Zero imports from Spring (`org.springframework..`), Jackson (`com.fasterxml.jackson..`), AWS SDK (`software.amazon.awssdk..`, `com.amazonaws..`), `platform..`, or `features..`.
2. `com.wireapproval.platform..` (`runtime`, `config`, `identity`, `web`, `persistence`, `integrations`, `archiver`):
   - Lambda/Boot entry points, `RequestIdentityResolver`, global `ApiExceptionHandler`, `WireApprovalRepository` adapters, `StepFunctionsGateway` / `VendorDirectoryGateway` ports, `StepFunctionsArnResolver`, `VersionedGatewaySelector`, and S3 Object Lock stream archiver.
   - Zero imports from `com.wireapproval.features..`.
   - **Zero-Churn Platform Rule:** Adding `features/<slice>/v<N+1>` or retiring `vN` must NOT modify `platform/`. `WireApprovalApplication` uses `FullyQualifiedAnnotationBeanNameGenerator` so identical class names across `v1..vN` never collide; `PlatformConfig` auto-selects the highest `VendorDirectoryGateway` version; slice configs resolve ARNs via `StepFunctionsArnResolver.resolve(VersionedGatewaySelector.extractVersionTag(...))`.
   - **Delivery: in-place vs new lane.** Compatible feature work edits the current baseline only. Breaking Step Functions / gate-topology changes clone `transfers` to `v(N+1)`; do not dual-edit two versions of the same slice.
3. `com.wireapproval.features.<slice>.v<N>..` (`transfers.v2`, `vendors.v2`):
   - Every class under `features` must live inside a versioned package (`features.<slice>.v<N>..`).
   - Zero cross-feature imports and zero cross-version imports (`v2` <-> `v1`), enforced via `SlicesRuleDefinition.slices()`.
   - Controllers and workflow services never import `software.amazon.awssdk..` or concrete repository adapters—depend only on `platform` port interfaces.
   - `*Response` records never declare a `taskToken` field or accessor.

## Testing Requirements
- Keep test dependencies (`archunit-junit5`, `jqwik`, `instancio-junit`) in `<scope>test</scope>` so `target/wire-approval-engine.jar` stays lean for Lambda SnapStart.
- Cover domain invariants (`RiskScoringService`, `SegregationOfDuties`, `HashChainService`) with `jqwik` `@Property` tests and synthetic `Instancio` builders in `com.wireapproval.shared.testing.WireDomainFactories`.
