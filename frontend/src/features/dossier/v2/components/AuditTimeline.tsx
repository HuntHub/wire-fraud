import { shortHash } from "../../../../shared/domain/eligibility";
import type { Transfer } from "../../../../shared/domain/types";

export function AuditTimeline({ transfer }: { transfer: Transfer }) {
  return (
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
  );
}
