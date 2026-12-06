import { useTenant } from "../../../../platform/auth/TenantContext";
import { money, roleLabel } from "../../../../shared/domain/eligibility";
import type { Persona, Transfer } from "../../../../shared/domain/types";
import { policyPackFor } from "../policyPacks";

type SubmissionGuideProps = {
  persona: Persona;
  result: Transfer | null;
  duplicate: boolean;
  amount: string;
  bankEdited: boolean;
  isNewVendor: boolean;
  onOpenDossier: (id: string) => void;
};

function previewFlags(
  amountRaw: string,
  bankEdited: boolean,
  isNewVendor: boolean,
  highValue: number,
  mediumValue: number,
): string[] {
  const flags: string[] = [];
  const amount = Number.parseFloat(amountRaw);
  if (isNewVendor) flags.push("NEW_BENEFICIARY");
  if (bankEdited) flags.push("BANK_DETAILS_CHANGED");
  if (Number.isFinite(amount) && amount > highValue) flags.push("HIGH_VALUE");
  else if (Number.isFinite(amount) && amount >= mediumValue) flags.push("MEDIUM_VALUE");
  const hour = new Date().getHours();
  const day = new Date().getDay();
  if (day === 0 || day === 6 || hour < 8 || hour >= 18) {
    flags.push("AFTER_HOURS_SUBMISSION");
  }
  return flags;
}

function formatUsd(n: number): string {
  return n.toLocaleString("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 0 });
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
  const { tenant } = useTenant();
  const pack = policyPackFor(tenant.id);
  const flags = previewFlags(amount, bankEdited, isNewVendor, pack.highValue, pack.mediumValue);

  return (
    <aside className="rounded-sm bg-card p-5 ring-1 ring-line">
      <h2 className="text-lg font-semibold">Live risk preview</h2>
      <p className="mt-1 text-sm text-[#4C6578]">
        How {tenant.name} is likely to route this wire before you send it.
      </p>
      <div className="mt-3 flex min-h-[3.5rem] flex-wrap content-start gap-2">
        {flags.length === 0 && <span className="text-xs text-[#4C6578]">No elevated risk signals yet.</span>}
        {flags.map((flag) => (
          <span key={flag} className="rounded-sm bg-[#F4E7CF] px-2 py-0.5 text-xs text-hold">
            {roleLabel(flag)}
          </span>
        ))}
      </div>
      <ul className="mt-4 space-y-2 text-sm leading-6 text-[#314556]">
        <li>
          Under {formatUsd(pack.mediumValue)} to an unchanged known vendor stays with a finance manager.
        </li>
        <li>
          {formatUsd(pack.mediumValue)} to {formatUsd(pack.highValue)} needs a finance manager, then a controller.
        </li>
        <li>
          Over {formatUsd(pack.highValue)}, a new vendor, or changed bank details waits for a callback, then dual
          approval from controller and VP finance.
        </li>
      </ul>
      {result && (
        <div className="mt-4 border border-line bg-white p-3">
          <p className="text-xs text-[#4C6578]">{duplicate ? "Same wire returned" : "Wire accepted"}</p>
          <p className="mt-1 text-sm font-semibold">{money(result.amount, result.currency)}</p>
          <p className="mt-1 text-sm text-[#314556]">{roleLabel(result.status)}</p>
          {result.riskFlags.length > 0 && (
            <div className="mt-2 flex flex-wrap gap-1">
              {result.riskFlags.map((flag) => (
                <span key={flag} className="rounded-sm bg-[#F4E7CF] px-2 py-0.5 text-[10px] text-hold">
                  {roleLabel(flag)}
                </span>
              ))}
            </div>
          )}
          <button type="button" className="mt-3 text-sm font-semibold text-fed" onClick={() => onOpenDossier(result.transferId)}>
            Open the dossier
          </button>
        </div>
      )}
      <p className="relative mt-4 text-sm text-hold">
        <span className="invisible" aria-hidden="true">
          You are signed in as Finance Manager. Only a submitter can send a wire.
        </span>
        {persona.role !== "SUBMITTER" && (
          <span className="absolute inset-x-0 top-0">
            You are signed in as {persona.name}. Only a submitter can send a wire.
          </span>
        )}
      </p>
    </aside>
  );
}
