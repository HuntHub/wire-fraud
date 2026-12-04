# Required checks for `main` (maker-checker)

Configure GitHub branch protection (or rulesets) on `main` with the jobs below.

**GitHub Free + private repos cannot enable branch protection / rulesets.** Use GitHub Pro, an org plan, or make the repo public first — otherwise these checks can still *run* on PRs but cannot be *required* to merge.

## Required status checks
1. `Deterministic, Slice and Empirical Gate` (job in `.github/workflows/agent-governance.yml`)
2. `Independent Architectural Audit` (deterministic `./scripts/audit-architecture`; fails closed)

## Review / merge rules
- Require at least one approving review from someone other than the PR author (or CODEOWNERS).
- Dismiss stale approvals on new pushes.
- Block force pushes and deletions on `main`.
- Do not allow administrators to bypass these checks in production repos.

## Optional LLM second opinion
If `OPENAI_API_KEY` is configured, the workflow also posts a Codex read-only audit comment. That job is **supplemental** and must not soft-skip the deterministic audit.

