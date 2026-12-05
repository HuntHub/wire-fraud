import { useState } from "react";
import { gateBlockReason, money, roleLabel } from "../../../../shared/domain/eligibility";
import type { Gate, Persona, Transfer } from "../../../../shared/domain/types";
import { StatusStamp } from "../../../../shared/ui/StatusStamp";

type TriageWireCardProps = {
  persona: Persona;
  transfer: Transfer;
  isSigning: boolean;
  onOpenDossier: (id: string) => void;
  onInlineDecision: (
    transferId: string,
    gate: Gate,
    decision: "APPROVE" | "REJECT",
    notes: string,
  ) => Promise<void>;
};

export function TriageWireCard({
  persona,
  transfer,
  isSigning,
  onOpenDossier,
  onInlineDecision,
}: TriageWireCardProps) {
  const [activeGateKey, setActiveGateKey] = useState<string | null>(null);
  const [notes, setNotes] = useState("");

  const actionableGates = transfer.gates.filter(
    (gate) => gate.status === "PENDING" && gateBlockReason(persona, transfer, gate) == null,
  );
  const selectedGate =
    actionableGates.find((gate) => `${gate.gateType}:${gate.slot}` === activeGateKey) ?? null;

  async function submitDecision(decision: "APPROVE" | "REJECT") {
    if (!selectedGate) return;
    await onInlineDecision(transfer.transferId, selectedGate, decision, notes);
    setActiveGateKey(null);
    setNotes("");
  }

  return (
    <article className="rounded-sm bg-card p-4 shadow-slip ring-1 ring-line">
      <div className="flex min-w-0 flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex flex-wrap items-baseline gap-2">
            <h3 className="text-base font-semibold text-ink">{transfer.vendorName}</h3>
            <span className="font-mono text-sm font-semibold text-fed">
              {money(transfer.amount, transfer.currency)}
            </span>
          </div>
          <p className="mt-0.5 break-all font-mono text-[11px] text-[#4C6578]">
            {transfer.transferId} · sender {transfer.submittedBy} · acct {transfer.accountNumberMasked}
          </p>
        </div>
        <div className="flex min-w-0 flex-wrap items-center gap-2">
          <StatusStamp status={transfer.status} />
          <button
            type="button"
            onClick={() => onOpenDossier(transfer.transferId)}
            className="shrink-0 rounded-sm border border-line bg-paper px-2.5 py-1 text-xs font-semibold text-ink"
          >
            Full dossier
          </button>
        </div>
      </div>

      <div className="mt-3 flex min-h-[1.5rem] flex-wrap items-center gap-2">
        <span
          className={`rounded-sm px-2 py-0.5 font-mono text-xs font-semibold ${
            transfer.riskScore >= 50
              ? "bg-[#F8E8E4] text-stamp"
              : transfer.riskScore >= 25
                ? "bg-[#FBF3E0] text-[#8E5B10]"
                : "bg-[#E7F0F6] text-fed"
          }`}
        >
          Risk {transfer.riskScore}
        </span>
        <span className="rounded-sm bg-paper px-2 py-0.5 font-mono text-xs text-[#314556]">
          {transfer.approvalTier ?? "UNSCORED"}
        </span>
        {transfer.requiresCallback && transfer.verifiedCallbackPhone ? (
          <span className="rounded-sm bg-[#FBF3E0] px-2 py-0.5 font-mono text-xs text-[#8E5B10]">
            Call {transfer.verifiedCallbackPhone}
          </span>
        ) : (
          <span className="rounded-sm bg-paper px-2 py-0.5 font-mono text-xs text-[#8AA0B2]">
            No callback
          </span>
        )}
        {transfer.riskFlags.map((flag) => (
          <span key={flag} className="rounded-sm bg-[#E7F0F6] px-2 py-0.5 font-mono text-xs text-[#314556]">
            {flag}
          </span>
        ))}
      </div>

      <div className="mt-3 space-y-2">
        {transfer.gates.length === 0 && (
          <p className="min-h-[2.75rem] text-xs leading-5 text-[#4C6578]">Workflow scoring in progress…</p>
        )}
        {transfer.gates.map((gate) => {
          const key = `${gate.gateType}:${gate.slot}`;
          const reason = gateBlockReason(persona, transfer, gate);
          const actionable = gate.status === "PENDING" && reason == null;
          const expanded = selectedGate != null && `${selectedGate.gateType}:${selectedGate.slot}` === key;
          return (
            <div key={key} className="min-w-0 rounded-sm border border-line bg-paper px-2.5 py-2">
              <div className="flex min-w-0 flex-wrap items-center justify-between gap-2">
                <p className="font-mono text-[11px] text-[#4C6578]">
                  {gate.gateType} {gate.slot} · {roleLabel(gate.requiredRole)} · {gate.status}
                </p>
                {actionable ? (
                  <button
                    type="button"
                    onClick={() => setActiveGateKey(expanded ? null : key)}
                    className="min-w-[6.75rem] shrink-0 rounded-sm bg-release px-2.5 py-1 text-xs font-semibold text-white"
                  >
                    {expanded ? "Hide sign-off" : "Quick-sign"}
                  </button>
                ) : (
                  <span className="invisible min-w-[6.75rem] shrink-0 rounded-sm px-2.5 py-1 text-xs font-semibold">
                    Hide sign-off
                  </span>
                )}
              </div>
              <p className="mt-1 min-h-[2.5rem] text-xs leading-5 text-[#4C6578]">
                {gate.status === "PENDING" && reason
                  ? reason
                  : gate.status === "PENDING" && actionable
                    ? "Ready for your signature."
                    : "No action required on this gate."}
              </p>
              {expanded && selectedGate && (
                <div className="mt-2 border-t border-line pt-2">
                  <label className="block text-xs font-semibold text-[#314556]">
                    Verification / audit note
                    <input
                      value={notes}
                      onChange={(event) => setNotes(event.target.value)}
                      placeholder={
                        selectedGate.gateType === "CALLBACK"
                          ? "Confirmed amount & account with treasury contact on file"
                          : "Verified invoice & PO match"
                      }
                      className="mt-1 block w-full rounded-sm border border-line bg-white px-2.5 py-1.5 text-base font-normal text-ink"
                    />
                  </label>
                  <div className="mt-2.5 flex flex-wrap gap-2">
                    <button
                      type="button"
                      disabled={isSigning}
                      onClick={() => submitDecision("APPROVE")}
                      className="min-w-[11.5rem] rounded-sm bg-release px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                    >
                      {selectedGate.gateType === "CALLBACK" ? "Mark callback verified" : "Approve gate"}
                    </button>
                    <button
                      type="button"
                      disabled={isSigning}
                      onClick={() => submitDecision("REJECT")}
                      className="rounded-sm bg-stamp px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                    >
                      Reject wire
                    </button>
                    <button
                      type="button"
                      disabled={isSigning}
                      onClick={() => setActiveGateKey(null)}
                      className="rounded-sm border border-line bg-white px-3 py-1.5 text-xs font-semibold text-ink"
                    >
                      Cancel
                    </button>
                  </div>
                </div>
              )}
            </div>
          );
        })}
      </div>
    </article>
  );
}
