import { useMemo, useState } from "react";
import { gateBlockReason, money, roleLabel } from "./eligibility";
import type { Persona, Transfer } from "./types";

const STATUSES = [
  "ALL",
  "INITIATED",
  "SCREENING",
  "PENDING_CALLBACK",
  "PENDING_APPROVAL",
  "APPROVED_FOR_RELEASE",
  "REJECTED",
  "EXPIRED",
  "QUARANTINED",
];

type Props = {
  persona: Persona;
  transfers: Transfer[];
  onOpen: (id: string) => void;
};

export function Queue({ persona, transfers, onOpen }: Props) {
  const [status, setStatus] = useState("ALL");
  const [query, setQuery] = useState("");
  const rows = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return transfers.filter((transfer) => {
      const statusMatch = status === "ALL" || transfer.status === status;
      const text = `${transfer.vendorName} ${transfer.transferId}`.toLowerCase();
      return statusMatch && (needle === "" || text.includes(needle));
    });
  }, [transfers, status, query]);

  return (
    <section>
      <div className="flex flex-col gap-3 sm:flex-row">
        <label className="text-sm font-semibold" htmlFor="status-filter">
          Status
          <select
            id="status-filter"
            className="mt-1 block rounded-sm border border-line bg-white px-3 py-2 font-normal"
            value={status}
            onChange={(event) => setStatus(event.target.value)}
          >
            {STATUSES.map((item) => (
              <option key={item} value={item}>
                {item === "ALL" ? "All statuses" : item.replaceAll("_", " ")}
              </option>
            ))}
          </select>
        </label>
        <label className="text-sm font-semibold sm:flex-1" htmlFor="queue-search">
          Find
          <input
            id="queue-search"
            className="mt-1 block w-full rounded-sm border border-line bg-white px-3 py-2 font-normal"
            placeholder="Vendor or wire id"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </label>
      </div>
      {rows.length === 0 ? (
        <p className="mt-6 rounded-sm bg-card px-4 py-8 text-sm ring-1 ring-line">No wires match this filter.</p>
      ) : (
        <ul className="mt-4 space-y-3">
          {rows.map((transfer) => (
            <li key={transfer.transferId}>
              <button
                type="button"
                onClick={() => onOpen(transfer.transferId)}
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
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

export function StatusStamp({ status }: { status: string }) {
  const tone =
    status === "APPROVED_FOR_RELEASE"
      ? "border-release text-release"
      : status === "REJECTED" || status === "EXPIRED" || status === "QUARANTINED"
        ? "border-stamp text-stamp"
        : status.startsWith("PENDING")
          ? "border-hold text-hold"
          : "border-fed text-fed";
  return (
    <span className={`border-2 px-2 py-1 font-mono text-[11px] font-medium tracking-[0.14em] ${tone}`}>
      {status.replaceAll("_", " ")}
    </span>
  );
}
