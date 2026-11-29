import { RequireRole } from "../../../../platform/rbac/RequireRole";
import { money } from "../../../../shared/domain/eligibility";
import type { Persona, Transfer } from "../../../../shared/domain/types";

type SubmissionGuideProps = {
  persona: Persona;
  result: Transfer | null;
  duplicate: boolean;
  onOpenDossier: (id: string) => void;
};

export function SubmissionGuide({ persona, result, duplicate, onOpenDossier }: SubmissionGuideProps) {
  return (
    <aside className="rounded-sm bg-card p-5 ring-1 ring-line">
      <h2 className="text-lg font-semibold">What this submission will do</h2>
      <ul className="mt-3 space-y-2 text-sm leading-6 text-[#314556]">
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
