import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { PERSONAS } from "../../shared/domain/types";
import { useCognitoAuth } from "../auth/CognitoAuthContext";
import { usePersona } from "../auth/PersonaContext";
import { useTenant } from "../auth/TenantContext";
import { useActiveFlags, useFeatureVersionSelector } from "../flags/FlagContext";
import { canAccessFeature, defaultFeatureForRole } from "../rbac/deskCapabilities";
import {
  FeatureSlot,
  listRegisteredFeatures,
  resolveFeatureVersion,
} from "./FeatureSlot";
import type { FeatureName, VersionKey } from "./slotTypes";

const CORE_NAV_ORDER: ReadonlyArray<{ id: FeatureName; label: string }> = [
  { id: "submit", label: "Submit" },
  { id: "queue", label: "Queue" },
  { id: "dossier", label: "Dossier" },
];

function formatFeatureLabel(feature: string): string {
  return feature
    .replace(/[-_]+/g, " ")
    .replace(/\b\w/g, (char) => char.toUpperCase());
}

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
  const { persona, setPersona, lockedToSession } = usePersona();
  const { tenant, allowedTenants, setTenantId } = useTenant();
  const cognito = useCognitoAuth();
  const activeFlags = useActiveFlags();
  const selectVersionFlag = useFeatureVersionSelector();
  const registeredFeatures = useMemo(() => listRegisteredFeatures(), []);

  const navItems = useMemo(() => {
    const registeredIds = new Set(registeredFeatures.map((entry) => entry.feature));
    const core = CORE_NAV_ORDER.filter((item) => registeredIds.has(item.id));
    const coreIds = new Set(core.map((item) => item.id));
    const extras = registeredFeatures
      .filter((entry) => !coreIds.has(entry.feature))
      .sort((left, right) => left.feature.localeCompare(right.feature))
      .map((entry) => ({ id: entry.feature, label: formatFeatureLabel(entry.feature) }));
    return [...core, ...extras].filter((item) => canAccessFeature(persona.role, item.id));
  }, [persona.role, registeredFeatures]);

  const multiVersionSlots = useMemo(
    () =>
      registeredFeatures.filter(
        (entry) => entry.versions.length > 1 && canAccessFeature(persona.role, entry.feature),
      ),
    [persona.role, registeredFeatures],
  );

  const [requestedView, setRequestedView] = useState<FeatureName | null>(null);
  const [selectedTransferId, setSelectedTransferId] = useState<string | null>(null);
  const view =
    requestedView !== null && canAccessFeature(persona.role, requestedView)
      ? requestedView
      : defaultFeatureForRole(persona.role);

  const { data: clock = nyClock(new Date()) } = useQuery({
    queryKey: ["ny-clock"],
    queryFn: () => nyClock(new Date()),
    refetchInterval: 30_000,
  });

  function openDossier(id: string) {
    setSelectedTransferId(id);
    setRequestedView("dossier");
  }

  function cycleSlotVersion(feature: FeatureName, versions: ReadonlyArray<VersionKey>) {
    const current = resolveFeatureVersion(feature, versions, activeFlags) ?? versions[0];
    const nextIndex = (versions.indexOf(current) + 1) % versions.length;
    const nextVersion = versions[nextIndex];
    const flagKey = nextIndex === 0 ? null : `${feature}_${nextVersion}`;
    selectVersionFlag(feature, flagKey);
  }

  return (
    <div className="min-h-screen w-full min-w-0 overflow-x-hidden overscroll-x-none text-ink">
      <header className="w-full overflow-x-hidden bg-deep text-[#D5E4F2]">
        <div className="mx-auto flex w-full min-w-0 max-w-6xl flex-col gap-4 px-4 py-4 md:px-6">
          <div className="flex min-w-0 flex-wrap items-end justify-between gap-3">
            <div className="min-w-0">
              <p className="font-mono text-[11px] tracking-[0.28em] text-[#8FB4D4]">WIRE DESK</p>
              <h1 className="text-xl font-semibold tracking-tight text-white sm:text-2xl">
                Nothing moves on one signature.
              </h1>
            </div>
            <div className="flex min-w-0 flex-wrap items-center gap-2.5">
              {multiVersionSlots.map(({ feature, versions }) => {
                const activeVersion =
                  resolveFeatureVersion(feature, versions, activeFlags) ?? versions[0];
                const isExperimental = activeVersion !== versions[0];
                return (
                  <button
                    key={feature}
                    type="button"
                    onClick={() => cycleSlotVersion(feature, versions)}
                    aria-label={`Switch ${feature} slice version`}
                    className={`rounded-sm border px-2.5 py-1 font-mono text-[11px] tracking-wider ${
                      isExperimental
                        ? "border-[#F4C56D] bg-[#1C4E7D] text-[#F4C56D]"
                        : "border-[#35597A] bg-transparent text-[#A9C6DE]"
                    }`}
                  >
                    SLOT {feature}: {activeVersion} ({versions.join("/")})
                  </button>
                );
              })}
              <p className="font-mono text-xs text-[#D5E4F2]">New York {clock}</p>
              {cognito.enabled && cognito.session && (
                <button
                  type="button"
                  className="max-w-full truncate rounded-sm border border-[#35597A] px-2.5 py-1 font-mono text-[11px] tracking-wider text-[#A9C6DE]"
                  onClick={() => cognito.logout()}
                >
                  Sign out ({cognito.session.username})
                </button>
              )}
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <p className="font-mono text-[11px] tracking-wider text-[#8FB4D4]">TENANT</p>
            {allowedTenants.map((candidate) => {
              const active = candidate.id === tenant.id;
              return (
                <button
                  key={candidate.id}
                  type="button"
                  onClick={() => setTenantId(candidate.id)}
                  className={`rounded-sm border px-3 py-1.5 text-sm ${
                    active
                      ? "border-[#F4C56D] bg-[#1C4E7D] text-white"
                      : "border-[#35597A] bg-transparent text-[#D5E4F2]"
                  }`}
                >
                  {candidate.name}
                </button>
              );
            })}
          </div>
          {lockedToSession ? (
            <div className="rounded-sm border border-[#F4C56D] bg-[#1C4E7D] px-3 py-2 text-left sm:max-w-sm">
              <p className="font-mono text-[11px] tracking-wider text-[#F4C56D]">SIGNED IN</p>
              <p className="mt-1 font-mono text-[11px] tracking-wider">::{persona.userId}</p>
              <p className="mt-1 text-sm text-white">{persona.name}</p>
              <p className="block truncate text-xs text-[#A9C6DE]">{persona.duty}</p>
              <p className="mt-1 truncate font-mono text-[10px] tracking-wide text-[#8FB4D4]">{persona.role}</p>
              <p className="mt-2 text-xs text-[#A9C6DE]">
                Actor comes from Cognito. Sign out and sign in as another operator to change role.
              </p>
            </div>
          ) : (
            <div className="flex min-w-0 flex-wrap gap-2" role="radiogroup" aria-label="Operator">
              {PERSONAS.map((candidate) => {
                const active = candidate.userId === persona.userId;
                return (
                  <button
                    key={candidate.userId}
                    type="button"
                    role="radio"
                    aria-checked={active}
                    onClick={() => setPersona(candidate)}
                    className={`w-[calc(50%-0.25rem)] max-w-[11rem] rounded-sm border px-3 py-2 text-left sm:w-[11rem] ${
                      active
                        ? "border-[#F4C56D] bg-[#1C4E7D] text-white"
                        : "border-[#35597A] bg-transparent text-[#D5E4F2]"
                    }`}
                  >
                    <span className="block font-mono text-[11px] tracking-wider">::{candidate.userId}</span>
                    <span className="mt-1 block text-sm">{candidate.name}</span>
                    <span className="block truncate text-xs text-[#A9C6DE]">{candidate.duty}</span>
                    <span className="mt-1 block truncate font-mono text-[10px] tracking-wide text-[#8FB4D4]">
                      {candidate.role}
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </header>

      <div className="mx-auto w-full min-w-0 max-w-6xl px-4 py-5 md:px-6">
        <p className="max-w-3xl text-sm leading-6 text-[#314556]">
          A wire stays here until someone other than the sender signs. High-risk wires wait for a
          phone call to the number already on file.
        </p>
        <nav className="mt-5 flex flex-wrap gap-2" aria-label="Desk views">
          {navItems.map(({ id, label }) => (
            <button
              key={id}
              type="button"
              disabled={id === "dossier" && !selectedTransferId}
              onClick={() => setRequestedView(id)}
              className={`rounded-sm px-3 py-2 text-sm font-semibold ring-1 ${
                view === id
                  ? "bg-fed text-white ring-fed"
                  : "bg-card text-ink ring-line disabled:text-[#8AA0B2]"
              }`}
            >
              {label}
            </button>
          ))}
        </nav>
        <main className="mt-5 min-w-0">
          {canAccessFeature(persona.role, view) ? (
            <FeatureSlot
              feature={view}
              selectedTransferId={selectedTransferId}
              onStageTransfer={setSelectedTransferId}
              onOpenDossier={openDossier}
            />
          ) : (
            <p className="text-sm text-[#314556]" role="status">
              This desk view is not available for your role.
            </p>
          )}
        </main>
      </div>
    </div>
  );
}
