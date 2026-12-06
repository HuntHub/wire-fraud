import { roleLabel } from "../../../../shared/domain/eligibility";
import type { Transfer } from "../../../../shared/domain/types";

export function AuditTimeline({ transfer }: { transfer: Transfer }) {
  return (
    <section className="rounded-sm bg-card p-5 ring-1 ring-line">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-lg font-semibold">Audit timeline</h3>
        {transfer.hashChainValid != null && (
          <span
            className={`border px-2 py-1 text-[11px] font-semibold tracking-wide ${
              transfer.hashChainValid ? "border-release text-release" : "border-stamp text-stamp"
            }`}
          >
            {transfer.hashChainValid ? "Records verified" : "Records failed verification"}
          </span>
        )}
      </div>
      <ol className="mt-4 space-y-4">
        {transfer.events.map((event, index) => (
          <li key={event.eventId} className="grid grid-cols-[1.25rem_minmax(0,1fr)] gap-3">
            <span className="mt-1 text-xs font-semibold text-fed">{String(index + 1).padStart(2, "0")}</span>
            <div>
              <p className="text-sm font-semibold">
                {roleLabel(event.eventType)} · {roleLabel(event.previousStatus)} → {roleLabel(event.newStatus)}
              </p>
              <p className="text-[11px] text-[#4C6578]">
                {event.timestamp} · {event.actorId} · {roleLabel(event.actorRole)}
              </p>
              {event.notes && <p className="mt-1 text-sm">{event.notes}</p>}
            </div>
          </li>
        ))}
        {transfer.events.length === 0 && <li className="text-sm text-[#4C6578]">No audit events on this wire.</li>}
      </ol>
    </section>
  );
}
