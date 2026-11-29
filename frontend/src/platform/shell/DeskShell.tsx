import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { PERSONAS } from "../../shared/domain/types";
import { usePersona } from "../auth/PersonaContext";
import { FeatureSlot } from "./FeatureSlot";
import type { FeatureName } from "./slotTypes";

function nyClock(now: Date): string {
  return new Intl.DateTimeFormat("en-US", {
    timeZone: "America/New_York",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(now);
}

export function DeskShell() {
  const { persona, setPersona } = usePersona();
  const [view, setView] = useState<FeatureName>("submit");
  const [selectedTransferId, setSelectedTransferId] = useState<string | null>(null);

  const { data: clock = nyClock(new Date()) } = useQuery({
    queryKey: ["ny-clock"],
    queryFn: () => nyClock(new Date()),
    refetchInterval: 30_000,
  });

  function openDossier(id: string) {
    setSelectedTransferId(id);
    setView("dossier");
  }

  return (
    <div className="min-h-screen text-ink">
      <header className="bg-deep text-[#D5E4F2]">
        <div className="mx-auto flex max-w-6xl flex-col gap-4 px-4 py-4 md:px-6">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div>
              <p className="font-mono text-[11px] tracking-[0.28em] text-[#8FB4D4]">WIRE DESK</p>
              <h1 className="text-2xl font-semibold tracking-tight text-white">Nothing moves on one signature.</h1>
            </div>
            <p className="font-mono text-xs text-[#D5E4F2]">New York {clock}</p>
          </div>
          <div className="flex gap-2 overflow-x-auto pb-1" role="radiogroup" aria-label="Operator">
            {PERSONAS.map((candidate) => {
              const active = candidate.userId === persona.userId;
              return (
                <button
                  key={candidate.userId}
                  type="button"
                  role="radio"
                  aria-checked={active}
                  onClick={() => setPersona(candidate)}
                  className={`min-w-[11rem] rounded-sm border px-3 py-2 text-left ${
                    active ? "border-[#F4C56D] bg-[#1C4E7D] text-white" : "border-[#35597A] bg-transparent text-[#D5E4F2]"
                  }`}
                >
                  <span className="block font-mono text-[11px] tracking-wider">
                    :: {candidate.userId} :: {candidate.role}
                  </span>
                  <span className="mt-1 block text-sm">{candidate.name}</span>
                  <span className="block text-xs text-[#A9C6DE]">{candidate.duty}</span>
                </button>
              );
            })}
          </div>
        </div>
      </header>

      <div className="mx-auto max-w-6xl px-4 py-5 md:px-6">
        <p className="max-w-3xl text-sm leading-6 text-[#314556]">
          A wire stays here until someone other than the sender signs. High-risk wires wait for a phone call to the number already on file.
        </p>
        <nav className="mt-5 flex gap-2" aria-label="Desk views">
          {(
            [
              ["submit", "Submit"],
              ["queue", "Queue"],
              ["dossier", "Dossier"],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              disabled={id === "dossier" && !selectedTransferId}
              onClick={() => setView(id)}
              className={`rounded-sm px-3 py-2 text-sm font-semibold ${
                view === id ? "bg-fed text-white" : "bg-card text-ink ring-1 ring-line disabled:text-[#8AA0B2]"
              }`}
            >
              {label}
            </button>
          ))}
        </nav>
        <main className="mt-5">
          <FeatureSlot
            feature={view}
            selectedTransferId={selectedTransferId}
            onStageTransfer={setSelectedTransferId}
            onOpenDossier={openDossier}
          />
        </main>
      </div>
    </div>
  );
}
