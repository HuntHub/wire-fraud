import { gateBlockReason, money, roleLabel } from "../../../../shared/domain/eligibility";
import type { Persona, Transfer } from "../../../../shared/domain/types";
import { StatusStamp } from "../../../../shared/ui/StatusStamp";

type TransferRowProps = {
  persona: Persona;
  transfer: Transfer;
  onOpenDossier: (id: string) => void;
};

export function TransferRow({ persona, transfer, onOpenDossier }: TransferRowProps) {
  return (
    <button
      type="button"
      onClick={() => onOpenDossier(transfer.transferId)}
      className="w-full rounded-sm bg-card px-4 py-4 text-left shadow-slip ring-1 ring-line"
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-base font-semibold">{transfer.vendorName}</p>
          <p className="font-mono text-sm">{money(transfer.amount, transfer.currency)}</p>
          <p className="mt-1 font-mono text-[11px] text-[#4C6578]">{transfer.transferId}</p>
        </div>
        <StatusStamp status={transfer.status} />
      </div>
      <div className="mt-3 flex flex-wrap items-center gap-2">
        <span className="font-mono text-xs">Score {transfer.riskScore}</span>
        {transfer.approvalTier && <span className="font-mono text-xs">{transfer.approvalTier}</span>}
        {transfer.riskFlags.map((flag) => (
          <span key={flag} className="rounded-full bg-[#E7F0F6] px-2 py-0.5 font-mono text-[11px]">
            {flag}
          </span>
        ))}
      </div>
      <div className="mt-3 flex flex-wrap gap-2">
        {transfer.gates.length === 0 && <span className="text-xs text-[#4C6578]">No open gates yet.</span>}
        {transfer.gates.map((gate) => {
          const reason = gateBlockReason(persona, transfer, gate);
          const actionable = gate.status === "PENDING" && reason == null;
          return (
            <span
              key={`${gate.gateType}-${gate.slot}`}
              className={`rounded-sm px-2 py-1 text-xs ${actionable ? "bg-[#E5F3EA] text-release" : "bg-paper text-[#4C6578]"}`}
            >
              {gate.gateType} {gate.slot} · {roleLabel(gate.requiredRole)} · {gate.status}
              {reason && gate.status === "PENDING" ? ` · ${reason}` : ""}
            </span>
          );
        })}
      </div>
    </button>
  );
}
