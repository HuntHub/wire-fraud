import { gateBlockReason, money } from "../../../../shared/domain/eligibility";
import type { Persona, Transfer } from "../../../../shared/domain/types";

const OPEN_STATUSES = new Set(["INITIATED", "SCREENING", "PENDING_CALLBACK", "PENDING_APPROVAL"]);

export function hasActionableGate(persona: Persona, transfer: Transfer): boolean {
  return transfer.gates.some(
    (gate) => gate.status === "PENDING" && gateBlockReason(persona, transfer, gate) == null,
  );
}

export function isOpenTransfer(transfer: Transfer): boolean {
  return OPEN_STATUSES.has(transfer.status);
}

type ExposureSummaryBarProps = {
  persona: Persona;
  transfers: Transfer[];
};

export function ExposureSummaryBar({ persona, transfers }: ExposureSummaryBarProps) {
  let openExposure = 0;
  let actionableCount = 0;
  let callbackHoldCount = 0;
  let highRiskOpenCount = 0;

  for (const transfer of transfers) {
    if (isOpenTransfer(transfer)) {
      const parsed = Number(transfer.amount);
      if (Number.isFinite(parsed)) {
        openExposure += parsed;
      }
      if (transfer.riskScore >= 50) {
        highRiskOpenCount += 1;
      }
    }
    if (transfer.status === "PENDING_CALLBACK") {
      callbackHoldCount += 1;
    }
    if (hasActionableGate(persona, transfer)) {
      actionableCount += 1;
    }
  }

  return (
    <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4" aria-label="Queue v2 triage summary">
      <div className="rounded-sm bg-card px-4 py-3 shadow-slip ring-1 ring-line">
        <p className="font-mono text-[11px] uppercase leading-snug tracking-wide text-[#4C6578]">
          Open Wire Exposure
        </p>
        <p className="mt-1 font-mono text-xl font-semibold text-ink">{money(openExposure, "USD")}</p>
      </div>
      <div className="rounded-sm bg-card px-4 py-3 shadow-slip ring-1 ring-line">
        <p className="font-mono text-[11px] uppercase leading-snug tracking-wide text-[#4C6578]">
          Ready For {persona.name}
        </p>
        <p className="mt-1 font-mono text-xl font-semibold text-release">{actionableCount}</p>
      </div>
      <div className="rounded-sm bg-card px-4 py-3 shadow-slip ring-1 ring-line">
        <p className="font-mono text-[11px] uppercase leading-snug tracking-wide text-[#4C6578]">
          Callback Holds
        </p>
        <p className="mt-1 font-mono text-xl font-semibold text-[#8E5B10]">{callbackHoldCount}</p>
      </div>
      <div className="rounded-sm bg-card px-4 py-3 shadow-slip ring-1 ring-line">
        <p className="font-mono text-[11px] uppercase leading-snug tracking-wide text-[#4C6578]">
          High-Risk Open (≥50)
        </p>
        <p className="mt-1 font-mono text-xl font-semibold text-stamp">{highRiskOpenCount}</p>
      </div>
    </div>
  );
}
