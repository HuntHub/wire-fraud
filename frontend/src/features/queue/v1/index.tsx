import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { usePersona } from "../../../platform/auth/PersonaContext";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import { listTransfers } from "./api";
import { QueueFilterBar } from "./components/QueueFilterBar";
import { TransferRow } from "./components/TransferRow";

export default function QueueFeature({ onOpenDossier }: DeskSlotProps) {
  const { persona } = usePersona();
  const [status, setStatus] = useState("ALL");
  const [query, setQuery] = useState("");

  const transfersQuery = useQuery({
    queryKey: ["transfers", "list", persona.userId, persona.role],
    queryFn: () => listTransfers(persona),
    refetchInterval: 4_000,
  });

  const rows = useMemo(() => {
    const transfers = transfersQuery.data ?? [];
    const needle = query.trim().toLowerCase();
    return transfers.filter((transfer) => {
      const statusMatch = status === "ALL" || transfer.status === status;
      const text = `${transfer.vendorName} ${transfer.transferId}`.toLowerCase();
      return statusMatch && (needle === "" || text.includes(needle));
    });
  }, [transfersQuery.data, status, query]);

  return (
    <section>
      {transfersQuery.error instanceof Error && (
        <p className="mb-4 border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {transfersQuery.error.message}
        </p>
      )}
      <QueueFilterBar status={status} query={query} onStatusChange={setStatus} onQueryChange={setQuery} />
      {rows.length === 0 ? (
        <p className="mt-6 rounded-sm bg-card px-4 py-8 text-sm ring-1 ring-line">No wires match this filter.</p>
      ) : (
        <ul className="mt-4 space-y-3">
          {rows.map((transfer) => (
            <li key={transfer.transferId}>
              <TransferRow persona={persona} transfer={transfer} onOpenDossier={onOpenDossier} />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
