import { useEffect, useState } from "react";
import { decideGate, getTransfer } from "./api";
import { gateBlockReason, money, roleLabel, shortHash } from "./eligibility";
import { StatusStamp } from "./Queue";
import type { Gate, Persona, Transfer } from "./types";

type Props = {
  persona: Persona;
  transferId: string;
  summary?: Transfer;
  onDecided: () => void;
};

export function Dossier({ persona, transferId, summary, onDecided }: Props) {
  const [transfer, setTransfer] = useState<Transfer | null>(summary ?? null);
  const [error, setError] = useState<string | null>(null);
  const [activeGate, setActiveGate] = useState<Gate | null>(null);
  const [notes, setNotes] = useState("");
  const [pending, setPending] = useState(false);

  useEffect(() => {
    let cancelled = false;
    const load = () => {
      getTransfer(persona, transferId)
        .then((detail) => {
          if (!cancelled) {
            setTransfer(detail);
            setError(null);
          }
        })
        .catch((reason: unknown) => {
          if (!cancelled) {
            setError(reason instanceof Error ? reason.message : "The dossier did not load.");
          }
        });
    };
    load();
    const timer = window.setInterval(load, 4000);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [persona, transferId]);

  async function decide(gate: Gate, decision: "APPROVE" | "REJECT") {
    setPending(true);
    setError(null);
    try {
      const updated = await decideGate(persona, transferId, gate.gateType, gate.slot, decision, notes);
      setTransfer(updated);
      setActiveGate(null);
      setNotes("");
      onDecided();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "The decision was not recorded.");
    } finally {
      setPending(false);
    }
  }

  if (!transfer) {
    return <p className="text-sm">{error ?? "Loading the dossier…"}</p>;
  }

  return (
    <section className="space-y-4">
      {error && (
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {error}
        </p>
      )}
      <article className="perforation rounded-sm bg-card pl-6 shadow-slip ring-1 ring-line">
        <div className="grid gap-4 p-5 md:grid-cols-[minmax(0,1fr)_auto]">
          <div>
            <p className="font-mono text-[11px] tracking-[0.18em] text-[#4C6578]">AUTHORIZATION SLIP</p>
            <h2 className="mt-1 text-2xl font-semibold">{transfer.vendorName}</h2>
            <p className="mt-2 font-mono text-xl">{money(transfer.amount, transfer.currency)}</p>
            <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
              <Detail label="Routing" value={transfer.routingNumber} mono />
              <Detail label="Account" value={transfer.accountNumberMasked} mono />
              <Detail label="Submitted by" value={transfer.submittedBy} mono />
              <Detail label="Tier" value={transfer.approvalTier ?? "Pending score"} />
              <Detail label="Score" value={String(transfer.riskScore)} mono />
              <Detail label="Callback" value={transfer.requiresCallback ? "Required" : "Not required"} />
            </dl>
            <div className="mt-3 flex flex-wrap gap-2">
              {transfer.riskFlags.length === 0 && <span className="text-xs text-[#4C6578]">No risk flags.</span>}
              {transfer.riskFlags.map((flag) => (
                <span key={flag} className="rounded-full bg-[#F4E7CF] px-2 py-1 font-mono text-[11px] text-hold">
                  {flag}
                </span>
              ))}
            </div>
          </div>
          <StatusStamp status={transfer.status} />
        </div>
        <div className="grid gap-3 border-t border-dashed border-line p-5 md:grid-cols-2">
          {transfer.gates.length === 0 && <p className="text-sm text-[#4C6578]">Gates appear here when the workflow pauses.</p>}
          {transfer.gates.map((gate) => {
            const reason = gateBlockReason(persona, transfer, gate);
            return (
              <div key={`${gate.gateType}-${gate.slot}`} className="border border-line bg-white p-3">
                <p className="font-mono text-[11px] tracking-wider text-[#4C6578]">
                  {gate.gateType} · {gate.slot}
                </p>
                <p className="mt-1 text-sm font-semibold">{roleLabel(gate.requiredRole)}</p>
                <p className="mt-3 border-b border-ink/30 font-mono text-sm">
                  {gate.resolvedBy ? `${gate.resolvedBy} · ${gate.status}` : "Signature line open"}
                </p>
                {gate.notes && <p className="mt-2 text-sm text-[#314556]">{gate.notes}</p>}
                {gate.status === "PENDING" && (
                  <div className="mt-3">
                    {reason ? (
                      <p className="text-xs text-[#4C6578]">{reason}</p>
                    ) : (
                      <button
                        type="button"
                        className="rounded-sm bg-fed px-3 py-2 text-sm font-semibold text-white"
                        onClick={() => {
                          setActiveGate(gate);
                          setNotes("");
                        }}
                      >
                        {gate.gateType === "CALLBACK" ? "Verify by phone" : "Sign this gate"}
                      </button>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </article>

      <section className="rounded-sm bg-card p-5 ring-1 ring-line">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-lg font-semibold">Audit timeline</h3>
          {transfer.hashChainValid != null && (
            <span
              className={`border px-2 py-1 font-mono text-[11px] tracking-wider ${
                transfer.hashChainValid ? "border-release text-release" : "border-stamp text-stamp"
              }`}
            >
              {transfer.hashChainValid ? "SHA-256 HASH CHAIN VERIFIED" : "SHA-256 HASH CHAIN FAILED"}
            </span>
          )}
        </div>
        <ol className="mt-4 space-y-4">
          {transfer.events.map((event, index) => (
            <li key={event.eventId} className="grid grid-cols-[1.25rem_minmax(0,1fr)] gap-3">
              <span className="mt-1 font-mono text-xs text-fed">{String(index + 1).padStart(2, "0")}</span>
              <div>
                <p className="text-sm font-semibold">
                  {event.eventType} · {event.previousStatus} → {event.newStatus}
                </p>
                <p className="font-mono text-[11px] text-[#4C6578]">
                  {event.timestamp} · {event.actorId} · {event.actorRole}
                </p>
                {event.notes && <p className="mt-1 text-sm">{event.notes}</p>}
                <p className="mt-1 font-mono text-[11px] text-[#4C6578]">
                  prev {shortHash(event.prevEventHash)} → {shortHash(event.currentHash)}
                </p>
              </div>
            </li>
          ))}
          {transfer.events.length === 0 && <li className="text-sm text-[#4C6578]">No audit events on this wire.</li>}
        </ol>
      </section>

      {activeGate && (
        <div className="fixed inset-0 z-10 flex items-end justify-center bg-[#101C2C]/50 p-4 sm:items-center" role="presentation">
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="gate-title"
            className="w-full max-w-lg rounded-sm bg-card p-5 shadow-slip"
            onSubmit={(event) => {
              event.preventDefault();
              void decide(activeGate, "APPROVE");
            }}
          >
            <h3 id="gate-title" className="text-lg font-semibold">
              {activeGate.gateType === "CALLBACK" ? "Callback verification" : "Approval signature"}
            </h3>
            {activeGate.gateType === "CALLBACK" && (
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
                className="mt-1 w-full rounded-sm border border-line px-3 py-2 font-normal"
                rows={3}
                value={notes}
                onChange={(event) => setNotes(event.target.value)}
              />
            </label>
            <div className="mt-4 flex flex-wrap gap-2">
              <button type="submit" disabled={pending} className="rounded-sm bg-release px-4 py-2 text-sm font-semibold text-white">
                {activeGate.gateType === "CALLBACK" ? "Mark callback verified" : "Approve"}
              </button>
              <button
                type="button"
                disabled={pending}
                className="rounded-sm bg-stamp px-4 py-2 text-sm font-semibold text-white"
                onClick={() => void decide(activeGate, "REJECT")}
              >
                Reject
              </button>
              <button type="button" className="px-3 py-2 text-sm" onClick={() => setActiveGate(null)}>
                Close
              </button>
            </div>
          </form>
        </div>
      )}
    </section>
  );
}

function Detail({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div>
      <dt className="text-[11px] uppercase tracking-wider text-[#4C6578]">{label}</dt>
      <dd className={mono ? "font-mono text-sm" : "text-sm"}>{value}</dd>
    </div>
  );
}
