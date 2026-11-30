# Wire dossier

Dossier shows the authorization slip, pending/resolved gates, and the tamper-evident audit timeline for one transfer.

## Sub-features

- `dossier-slip` shows vendor, amount, tier, score, flags, and status stamp.
- `dossier-gate-modal` signs via `Sign this gate` when opened from Submit (v1 path).
- `dossier-hash-chain` shows `SHA-256 HASH CHAIN VERIFIED` after a clean release.

## How to get to it (user POV)

- From Submit acceptance: `Open the dossier`.
- From Queue: open a row (`v1`) or `Full dossier` (`v2`).
- Nav `Dossier` stays disabled until a transfer id is staged.

## Driving it with verify-ui / Playwright

Preconditions:

- A transfer id is selected (staged from Submit or Queue).
- For SINGLE `$10k` Acme wires, Carol (`FINANCE_MANAGER`) can approve `APPROVAL / SLOT_1`.

- **Select Carol.** Click radio `/carol.*FINANCE_MANAGER/i`.
- **Approve (modal path).** Click `Sign this gate`, fill `#decision-notes`, click `Approve`.
- **Or arrive already approved** after Queue v2 inline quick-sign.
- **Proof.** Wait for exact texts `APPROVED FOR RELEASE` and `SHA-256 HASH CHAIN VERIFIED`. Screenshot (scripted: `04-dossier-released.png`). Assert page HTML/JSON never contains `taskToken`.

## Gotchas

- Alice cannot approve her own wire (403 / disabled UX).
- Parallel high-risk wires need Bob callback, then Dave + Eve — do not expect Carol alone.
- Hash chain invalid means stop and investigate; never “fix” by skipping verification UI.
