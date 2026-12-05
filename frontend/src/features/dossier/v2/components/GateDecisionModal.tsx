import type { Gate, Transfer } from "../../../../shared/domain/types";

type GateDecisionModalProps = {
  gate: Gate;
  transfer: Transfer;
  notes: string;
  pending: boolean;
  onNotesChange: (notes: string) => void;
  onDecision: (decision: "APPROVE" | "REJECT") => void;
  onClose: () => void;
};

export function GateDecisionModal({
  gate,
  transfer,
  notes,
  pending,
  onNotesChange,
  onDecision,
  onClose,
}: GateDecisionModalProps) {
  return (
    <div className="fixed inset-0 z-10 flex items-end justify-center bg-[#101C2C]/50 p-4 sm:items-center" role="presentation">
      <form
        role="dialog"
        aria-modal="true"
        aria-labelledby="gate-title"
        className="w-full max-w-lg rounded-sm bg-card p-5 shadow-slip"
        onSubmit={(event) => {
          event.preventDefault();
          onDecision("APPROVE");
        }}
      >
        <h3 id="gate-title" className="text-lg font-semibold">
          {gate.gateType === "CALLBACK" ? "Callback verification" : "Approval signature"}
        </h3>
        {gate.gateType === "CALLBACK" && (
          <div className="mt-3 border border-line bg-white p-3">
            <p className="text-sm">Call the number already on the vendor profile. Do not use a number from the email.</p>
            <p className="mt-2 font-mono text-lg">
              {transfer.verifiedCallbackPhone ?? "No verified callback number on file."}
            </p>
            {transfer.callbackContactName && <p className="text-sm">Ask for {transfer.callbackContactName}.</p>}
          </div>
        )}
        <label className="mt-4 block text-sm font-semibold" htmlFor="decision-notes">
          Notes
          <textarea
            id="decision-notes"
            className="mt-1 w-full rounded-sm border border-line px-3 py-2 text-base font-normal"
            rows={3}
            value={notes}
            onChange={(event) => onNotesChange(event.target.value)}
          />
        </label>
        <div className="mt-4 flex flex-wrap gap-2">
          <button
            type="submit"
            disabled={pending}
            className="min-w-[11.5rem] rounded-sm bg-release px-4 py-2 text-sm font-semibold text-white"
          >
            {gate.gateType === "CALLBACK" ? "Mark callback verified" : "Approve"}
          </button>
          <button
            type="button"
            disabled={pending}
            className="rounded-sm bg-stamp px-4 py-2 text-sm font-semibold text-white"
            onClick={() => onDecision("REJECT")}
          >
            Reject
          </button>
          <button type="button" className="px-3 py-2 text-sm" onClick={onClose}>
            Close
          </button>
        </div>
      </form>
    </div>
  );
}
