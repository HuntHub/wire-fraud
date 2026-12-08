# Required checks for `main` (maker-checker)

Configure GitHub branch protection (or rulesets) on `main` with the jobs below.

**GitHub Free + private repos cannot enable branch protection / rulesets.** This repo targets **public + Free**: Actions minutes on `ubuntu-latest` are free for public repos, and branch protection / required checks can be enabled. If the repo is ever made private again, Free still runs Actions (~$12/mo compute) but cannot require checks without Pro/org.

## Required status checks
1. `Deterministic, Slice and Empirical Gate` (job in `.github/workflows/agent-governance.yml`)
2. `Independent Architectural Audit` (deterministic `./scripts/audit-architecture`; fails closed)

## Production deploy
- `Deploy` (`.github/workflows/deploy.yml`) runs on `main` via GitHub OIDC → `wire-approval-gha-deploy`. Path-filtered jobs: **Deploy BE**, **Deploy infra**, **Deploy FE**. Not a PR required check — a post-merge ship.
- Free-tier: public repo + `ubuntu-latest` only; doc-only pushes are `paths-ignore`d so they do not burn a ship.

## Review / merge rules
- Require at least one approving review from someone other than the PR author (or CODEOWNERS).
- Dismiss stale approvals on new pushes.
- Block force pushes and deletions on `main`.
- Do not allow administrators to bypass these checks in production repos.

## Optional LLM second opinion
If `OPENAI_API_KEY` is configured, the workflow also posts a Codex read-only audit comment. That job is **supplemental** and must not soft-skip the deterministic audit.

