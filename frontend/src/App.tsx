import { useCallback, useEffect, useState } from "react";
import { listTransfers, seedVendors } from "./api";
import { Dossier } from "./Dossier";
import { Queue } from "./Queue";
import { SubmitWire } from "./SubmitWire";
import { PERSONAS, type Persona, type Transfer, type Vendor } from "./types";

type View = "submit" | "queue" | "dossier";

function nyClock(now: Date): string {
  return new Intl.DateTimeFormat("en-US", {
    timeZone: "America/New_York",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(now);
}

export function App() {
  const [persona, setPersona] = useState<Persona>(PERSONAS[0]);
  const [view, setView] = useState<View>("submit");
  const [vendors, setVendors] = useState<Vendor[]>([]);
  const [transfers, setTransfers] = useState<Transfer[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [clock, setClock] = useState(() => nyClock(new Date()));

  const refresh = useCallback(async (actor: Persona) => {
    const rows = await listTransfers(actor);
    setTransfers(rows);
  }, []);

  useEffect(() => {
    const timer = window.setInterval(() => setClock(nyClock(new Date())), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    let cancelled = false;
    seedVendors(persona)
      .then((seeded) => {
        if (cancelled) return;
        setVendors(seeded);
        setError(null);
        return refresh(persona);
      })
      .catch((reason: unknown) => {
        if (!cancelled) {
          setError(reason instanceof Error ? reason.message : "The desk could not reach the API.");
        }
      });
    return () => {
      cancelled = true;
    };
  }, [persona, refresh]);

  useEffect(() => {
    const timer = window.setInterval(() => {
      refresh(persona).catch((reason: unknown) => {
        setError(reason instanceof Error ? reason.message : "The desk could not refresh the queue.");
      });
    }, 4000);
    return () => window.clearInterval(timer);
  }, [persona, refresh]);

  function openTransfer(id: string) {
    setSelectedId(id);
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
        {error && (
          <p className="mt-4 border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
            {error}
          </p>
        )}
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
              disabled={id === "dossier" && !selectedId}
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
          {view === "submit" && (
            <SubmitWire
              persona={persona}
              vendors={vendors}
              onCreated={(transfer) => {
                setSelectedId(transfer.transferId);
                refresh(persona).catch((reason: unknown) => {
                  setError(reason instanceof Error ? reason.message : "The queue did not refresh.");
                });
              }}
              onOpen={openTransfer}
            />
          )}
          {view === "queue" && <Queue persona={persona} transfers={transfers} onOpen={openTransfer} />}
          {view === "dossier" && selectedId && (
            <Dossier
              persona={persona}
              transferId={selectedId}
              summary={transfers.find((transfer) => transfer.transferId === selectedId)}
              onDecided={() =>
                refresh(persona).catch((reason: unknown) => {
                  setError(reason instanceof Error ? reason.message : "The queue did not refresh.");
                })
              }
            />
          )}
        </main>
      </div>
    </div>
  );
}
