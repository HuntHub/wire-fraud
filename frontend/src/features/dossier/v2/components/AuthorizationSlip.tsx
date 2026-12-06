import { gateBlockReason, money, roleLabel } from "../../../../shared/domain/eligibility";
import type { Gate, Persona, Transfer } from "../../../../shared/domain/types";
import { DetailItem } from "../../../../shared/ui/DetailItem";
import { StatusStamp } from "../../../../shared/ui/StatusStamp";

type AuthorizationSlipProps = {
  persona: Persona;
  transfer: Transfer;
  onSelectGate: (gate: Gate) => void;
};

function gateProgressLabel(gate: Gate): string {
  if (gate.status === "APPROVED") return "Done";
  if (gate.status === "REJECTED") return "Rejected";
  if (gate.status === "VOIDED" || gate.status === "EXPIRED") return "Closed";
  return "Open";
}

export function AuthorizationSlip({ persona, transfer, onSelectGate }: AuthorizationSlipProps) {
  const pending = transfer.gates.filter((gate) => gate.status === "PENDING").length;
  const resolved = transfer.gates.filter((gate) => gate.status !== "PENDING").length;

  return (
    <article className="perforation rounded-sm bg-card pl-6 shadow-slip ring-1 ring-line">
      <div className="grid gap-4 p-5 md:grid-cols-[minmax(0,1fr)_auto]">
        <div>
          <p className="text-[11px] font-semibold tracking-[0.18em] text-[#4C6578]">AUTHORIZATION SLIP</p>
          <h2 className="mt-1 text-2xl font-semibold">{transfer.vendorName}</h2>
          <p className="mt-2 text-xl font-semibold">{money(transfer.amount, transfer.currency)}</p>
          <p className="mt-2 text-sm text-[#4C6578]">
            {resolved}/{transfer.gates.length || 0} approvals settled · {pending} open
          </p>
          <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
            <DetailItem label="Routing" value={transfer.routingNumber} mono />
            <DetailItem label="Account" value={transfer.accountNumberMasked} mono />
            <DetailItem label="Submitted by" value={transfer.submittedBy} />
            <DetailItem label="Tier" value={transfer.approvalTier ? roleLabel(transfer.approvalTier) : "Pending score"} />
            <DetailItem label="Risk score" value={String(transfer.riskScore)} />
            <DetailItem label="Callback" value={transfer.requiresCallback ? "Required" : "Not required"} />
          </dl>
          <div className="mt-3 flex flex-wrap gap-2">
            {transfer.riskFlags.length === 0 && <span className="text-xs text-[#4C6578]">No risk signals.</span>}
            {transfer.riskFlags.map((flag) => (
              <span key={flag} className="rounded-sm bg-[#F4E7CF] px-2 py-0.5 text-xs text-hold">
                {roleLabel(flag)}
              </span>
            ))}
          </div>
        </div>
        <StatusStamp status={transfer.status} />
      </div>
      <ol className="grid gap-3 border-t border-dashed border-line p-5 md:grid-cols-2">
        {transfer.gates.length === 0 && (
          <li className="text-sm text-[#4C6578]">Approvals appear here when the workflow pauses.</li>
        )}
        {transfer.gates.map((gate, index) => {
          const reason = gateBlockReason(persona, transfer, gate);
          return (
            <li key={`${gate.gateType}-${gate.slot}`} className="border border-line bg-white p-3">
              <p className="text-[11px] font-semibold tracking-wider text-[#4C6578]">
                Step {index + 1} · {roleLabel(gate.gateType)} · {gateProgressLabel(gate)}
              </p>
              <p className="mt-1 text-sm font-semibold">{roleLabel(gate.requiredRole)}</p>
              <p className="mt-3 border-b border-ink/30 text-sm">
                {gate.resolvedBy ? `${gate.resolvedBy} · ${roleLabel(gate.status)}` : "Signature line open"}
              </p>
              {gate.notes && <p className="mt-2 text-sm text-[#314556]">{gate.notes}</p>}
              <div className="mt-3 min-h-[2.5rem]">
                {gate.status === "PENDING" && reason && (
                  <p className="text-xs leading-5 text-[#4C6578]">{reason}</p>
                )}
                {gate.status === "PENDING" && !reason && (
                  <button
                    type="button"
                    className="min-w-[8.5rem] rounded-sm bg-fed px-3 py-2 text-sm font-semibold text-white"
                    onClick={() => onSelectGate(gate)}
                  >
                    {gate.gateType === "CALLBACK" ? "Verify by phone" : "Sign this gate"}
                  </button>
                )}
              </div>
            </li>
          );
        })}
      </ol>
    </article>
  );
}
