import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { usePersona } from "../../../platform/auth/PersonaContext";
import { useTenant } from "../../../platform/auth/TenantContext";
import { useFlash } from "../../../platform/feedback/FlashContext";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import type { Gate } from "../../../shared/domain/types";
import { QueueTriageSkeleton } from "../../../shared/ui/Skeleton";
import { decideGateInline, listTransfers } from "./api";
import { ExposureSummaryBar, hasActionableGate, isOpenTransfer } from "./components/ExposureSummaryBar";
import { TriageToolbar, type TriageLane, type TriageSort } from "./components/TriageToolbar";
import { TriageWireCard } from "./components/TriageWireCard";

export default function QueueFeatureV2({ onOpenDossier }: DeskSlotProps) {
  const { persona } = usePersona();
  const { tenant } = useTenant();
  const flash = useFlash();
  const queryClient = useQueryClient();
  const [lane, setLane] = useState<TriageLane>("OPEN");
  const [sortBy, setSortBy] = useState<TriageSort>("RISK_DESC");
  const [query, setQuery] = useState("");

  const transfersQuery = useQuery({
    queryKey: ["transfers", "list", tenant.id, persona.userId, persona.role],
    queryFn: () => listTransfers(persona),
    refetchInterval: 4_000,
  });

  const decisionMutation = useMutation({
    mutationFn: (params: {
      transferId: string;
      gate: Gate;
      decision: "APPROVE" | "REJECT";
      notes: string;
    }) =>
      decideGateInline(
        persona,
        params.transferId,
        params.gate.gateType,
        params.gate.slot,
        params.decision,
        params.notes,
      ),
    onSuccess: async (_updated, params) => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["transfers"] }),
        queryClient.invalidateQueries({ queryKey: ["transfer", params.transferId] }),
      ]);
      flash.success(params.decision === "APPROVE" ? "Approval recorded." : "Rejection recorded.");
    },
    onError: (error) => {
      flash.error(error instanceof Error ? error.message : "Could not record that decision.");
    },
  });

  const transfers = useMemo(() => transfersQuery.data ?? [], [transfersQuery.data]);

  const visibleTransfers = useMemo(() => {
    const needle = query.trim().toLowerCase();
    const filtered = transfers.filter((transfer) => {
      if (lane === "ACTIONABLE" && !hasActionableGate(persona, transfer)) return false;
      if (lane === "CALLBACK" && transfer.status !== "PENDING_CALLBACK") return false;
      if (lane === "OPEN" && !isOpenTransfer(transfer)) return false;
      if (lane === "RESOLVED" && isOpenTransfer(transfer)) return false;

      if (needle !== "") {
        const haystack = [
          transfer.vendorName,
          transfer.transferId,
          ...transfer.riskFlags,
          transfer.submittedBy,
        ]
          .join(" ")
          .toLowerCase();
        if (!haystack.includes(needle)) return false;
      }
      return true;
    });

    return [...filtered].sort((left, right) => {
      if (sortBy === "RISK_DESC") {
        const diff = right.riskScore - left.riskScore;
        if (diff !== 0) return diff;
      }
      if (sortBy === "AMOUNT_DESC") {
        const diff = Number(right.amount) - Number(left.amount);
        if (diff !== 0) return diff;
      }
      return right.createdAt.localeCompare(left.createdAt);
    });
  }, [transfers, lane, sortBy, query, persona]);

  const activeError =
    decisionMutation.error instanceof Error
      ? decisionMutation.error.message
      : transfersQuery.error instanceof Error
        ? transfersQuery.error.message
        : null;

  if (transfersQuery.isPending) {
    return (
      <section aria-label="Queue operator triage desk">
        <QueueTriageSkeleton />
      </section>
    );
  }

  return (
    <section aria-label="Queue operator triage desk">
      {activeError && (
        <p className="mb-4 border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {activeError}
        </p>
      )}

      <ExposureSummaryBar persona={persona} transfers={transfers} />

      <TriageToolbar
        lane={lane}
        sortBy={sortBy}
        query={query}
        onLaneChange={setLane}
        onSortChange={setSortBy}
        onQueryChange={setQuery}
      />

      {visibleTransfers.length === 0 ? (
        <p className="mt-5 rounded-sm bg-card px-4 py-8 text-sm ring-1 ring-line">
          No wires in this triage lane.
        </p>
      ) : (
        <ul className="mt-4 space-y-3">
          {visibleTransfers.map((transfer) => (
            <li key={transfer.transferId}>
              <TriageWireCard
                persona={persona}
                transfer={transfer}
                isSigning={decisionMutation.isPending}
                onOpenDossier={onOpenDossier}
                onInlineDecision={async (transferId, gate, decision, notes) => {
                  await decisionMutation.mutateAsync({ transferId, gate, decision, notes });
                }}
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
