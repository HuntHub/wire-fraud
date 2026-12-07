import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { usePersona } from "../../../platform/auth/PersonaContext";
import { useFlash } from "../../../platform/feedback/FlashContext";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import type { Gate } from "../../../shared/domain/types";
import { DossierSkeleton } from "../../../shared/ui/Skeleton";
import { decideGate, getTransfer } from "./api";
import { AuditTimeline } from "./components/AuditTimeline";
import { AuthorizationSlip } from "./components/AuthorizationSlip";
import { GateDecisionModal } from "./components/GateDecisionModal";

export default function DossierFeatureV2({ selectedTransferId }: DeskSlotProps) {
  const { persona } = usePersona();
  const flash = useFlash();
  const queryClient = useQueryClient();
  const [activeGate, setActiveGate] = useState<Gate | null>(null);
  const [notes, setNotes] = useState("");

  const dossierQuery = useQuery({
    queryKey: ["transfers", "detail", selectedTransferId, persona.userId, persona.role],
    queryFn: () => getTransfer(persona, selectedTransferId!),
    enabled: Boolean(selectedTransferId),
    refetchInterval: 4_000,
  });

  const decisionMutation = useMutation({
    mutationFn: ({ gate, decision, gateNotes }: { gate: Gate; decision: "APPROVE" | "REJECT"; gateNotes: string }) =>
      decideGate(persona, selectedTransferId!, gate.gateType, gate.slot, decision, gateNotes),
    onSuccess: (updated, variables) => {
      queryClient.setQueryData(["transfers", "detail", selectedTransferId, persona.userId, persona.role], updated);
      void queryClient.invalidateQueries({ queryKey: ["transfers"] });
      setActiveGate(null);
      setNotes("");
      flash.success(variables.decision === "APPROVE" ? "Approval recorded." : "Rejection recorded.");
    },
    onError: (error) => {
      flash.error(error instanceof Error ? error.message : "Could not record that decision.");
    },
  });

  if (!selectedTransferId) {
    return <p className="text-sm">Select a wire from the Queue or Submit view first.</p>;
  }

  const transfer = dossierQuery.data;
  const activeError =
    decisionMutation.error instanceof Error
      ? decisionMutation.error.message
      : dossierQuery.error instanceof Error
        ? dossierQuery.error.message
        : null;

  if (!transfer) {
    if (dossierQuery.isPending) {
      return <DossierSkeleton />;
    }
    return (
      <p className="text-sm text-stamp" role="alert">
        {activeError ?? "Dossier unavailable."}
      </p>
    );
  }

  return (
    <section className="space-y-4">
      {activeError && (
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {activeError}
        </p>
      )}
      <p className="text-[11px] font-semibold tracking-[0.18em] text-[#4C6578]">WIRE DOSSIER</p>
      <AuthorizationSlip
        persona={persona}
        transfer={transfer}
        onSelectGate={(gate) => {
          setActiveGate(gate);
          setNotes("");
        }}
      />
      <AuditTimeline transfer={transfer} />
      {activeGate && (
        <GateDecisionModal
          gate={activeGate}
          transfer={transfer}
          notes={notes}
          pending={decisionMutation.isPending}
          onNotesChange={setNotes}
          onDecision={(decision) => decisionMutation.mutate({ gate: activeGate, decision, gateNotes: notes })}
          onClose={() => setActiveGate(null)}
        />
      )}
    </section>
  );
}
