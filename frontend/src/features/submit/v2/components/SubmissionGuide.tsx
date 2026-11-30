import { RequireRole } from "../../../../platform/rbac/RequireRole";
import { money } from "../../../../shared/domain/eligibility";
import type { Persona, Transfer } from "../../../../shared/domain/types";

type SubmissionGuideProps = {
  persona: Persona;
  result: Transfer | null;
  duplicate: boolean;
  amount: string;
  bankEdited: boolean;
  isNewVendor: boolean;
  onOpenDossier: (id: string) => void;
};

function previewFlags(amountRaw: string, bankEdited: boolean, isNewVendor: boolean): string[] {
  const flags: string[] = [];
  const amount = Number.parseFloat(amountRaw);
  if (isNewVendor) flags.push("NEW_BENEFICIARY");
  if (bankEdited) flags.push("BANK_DETAILS_CHANGED");
  if (Number.isFinite(amount) && amount > 100_000) flags.push("HIGH_VALUE_OVER_100K");
  else if (Number.isFinite(amount) && amount >= 25_000) flags.push("MEDIUM_VALUE_25K_100K");
  const hour = new Date().getHours();
  const day = new Date().getDay();
  if (day === 0 || day === 6 || hour < 8 || hour >= 18) {
    flags.push("AFTER_HOURS_SUBMISSION");
  }
  return flags;
}

export function SubmissionGuide({
  persona,
  result,
  duplicate,
  amount,
  bankEdited,
  isNewVendor,
  onOpenDossier,
}: SubmissionGuideProps) {
  const flags = previewFlags(amount, bankEdited, isNewVendor);

  return (
    <aside className="rounded-sm bg-card p-5 ring-1 ring-line">
      <h2 className="text-lg font-semibold">Live risk preview</h2>
      <p className="mt-1 text-sm text-[#4C6578]">
        Estimated flags before submit (server score is authoritative).
      </p>
      <div className="mt-3 flex flex-wrap gap-2">
        {flags.length === 0 && <span className="text-xs text-[#4C6578]">No elevated flags yet.</span>}
        {flags.map((flag) => (
          <span key={flag} className="rounded-full bg-[#F4E7CF] px-2 py-1 font-mono text-[11px] text-hold">
            {flag}
          </span>
        ))}
      </div>
      <ul className="mt-4 space-y-2 text-sm leading-6 text-[#314556]">
        <li>Under $25,000 to an unchanged known vendor stays with Carol.</li>
        <li>$25,000 to $100,000 goes to Carol, then Dave.</li>
        <li>Over $100,000, a new vendor, or changed bank details waits for Bob’s callback, then Dave and Eve together.</li>
      </ul>
      {result && (
        <div className="mt-4 border border-line bg-white p-3">
          <p className="font-mono text-xs text-[#4C6578]">{duplicate ? "Same wire returned" : "Wire accepted"}</p>
          <p className="mt-1 font-mono text-sm">{result.transferId}</p>
          <p className="mt-1 text-sm">
            {money(result.amount, result.currency)} · {result.status}
          </p>
          {result.riskFlags.length > 0 && (
            <div className="mt-2 flex flex-wrap gap-1">
              {result.riskFlags.map((flag) => (
                <span key={flag} className="font-mono text-[10px] text-hold">
                  {flag}
                </span>
              ))}
            </div>
          )}
          <button type="button" className="mt-3 text-sm font-semibold text-fed" onClick={() => onOpenDossier(result.transferId)}>
            Open the dossier
          </button>
        </div>
      )}
      <RequireRole
        allow={["SUBMITTER"]}
        fallback={<p className="mt-4 text-sm text-hold">You are signed in as {persona.name}. Only Alice can submit.</p>}
      >
        {null}
      </RequireRole>
    </aside>
  );
}
