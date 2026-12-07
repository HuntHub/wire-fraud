import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { usePersona } from "../../../platform/auth/PersonaContext";
import { useTenant } from "../../../platform/auth/TenantContext";
import { useFlash } from "../../../platform/feedback/FlashContext";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import type { Transfer, WireDraft } from "../../../shared/domain/types";
import { FormField } from "../../../shared/ui/FormField";
import { SubmitGuideSkeleton, SubmitVendorsSkeleton } from "../../../shared/ui/Skeleton";
import { createTransfer, seedVendors } from "./api";
import { SubmissionGuide } from "./components/SubmissionGuide";

const NEW_VENDOR = "__new__";

const emptyDraft = (): WireDraft => ({
  vendorId: null,
  vendorName: "",
  amount: "",
  currency: "USD",
  routingNumber: "",
  accountNumber: "",
});

type SubmitVariables = {
  nextDraft: WireDraft;
  key: string;
  replay: boolean;
};

export default function SubmitWireFeatureV2({ onStageTransfer, onOpenDossier }: DeskSlotProps) {
  const { persona } = usePersona();
  const { tenant } = useTenant();
  const flash = useFlash();
  const queryClient = useQueryClient();
  const [selection, setSelection] = useState<string | null>(null);
  const [draft, setDraft] = useState<WireDraft>(emptyDraft);
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [lastKey, setLastKey] = useState<string | null>(null);
  const [lastDraft, setLastDraft] = useState<WireDraft | null>(null);
  const [result, setResult] = useState<Transfer | null>(null);
  const [duplicate, setDuplicate] = useState(false);
  const [validationError, setValidationError] = useState<string | null>(null);

  const vendorsQuery = useQuery({
    queryKey: ["vendors", tenant.id, persona.userId, persona.role],
    queryFn: () => seedVendors(persona),
  });

  const vendors = useMemo(() => vendorsQuery.data ?? [], [vendorsQuery.data]);
  const activeSelection = selection ?? vendors[0]?.vendorId ?? NEW_VENDOR;
  const selectedVendor = vendors.find((vendor) => vendor.vendorId === activeSelection);

  const form = useMemo(() => {
    if (!selectedVendor) {
      return draft;
    }
    return draft.vendorId === selectedVendor.vendorId
      ? draft
      : {
          vendorId: selectedVendor.vendorId,
          vendorName: selectedVendor.legalName,
          amount: draft.amount,
          currency: "USD",
          routingNumber: selectedVendor.verifiedRoutingNumber,
          accountNumber: selectedVendor.demoAccountNumber,
        };
  }, [draft, selectedVendor]);

  const bankEdited =
    selectedVendor != null &&
    (form.routingNumber !== selectedVendor.verifiedRoutingNumber || form.accountNumber !== selectedVendor.demoAccountNumber);

  const submitMutation = useMutation({
    mutationFn: ({ nextDraft, key }: SubmitVariables) => createTransfer(persona, nextDraft, key),
    onSuccess: (created, variables) => {
      const sameWire = result?.transferId === created.transferId && variables.replay;
      setResult(created);
      setDuplicate(sameWire || (variables.replay && lastKey === variables.key));
      setLastKey(variables.key);
      setLastDraft(variables.nextDraft);
      setValidationError(null);
      onStageTransfer(created.transferId);
      if (!variables.replay) {
        setIdempotencyKey(crypto.randomUUID());
      }
      void queryClient.invalidateQueries({ queryKey: ["transfers"] });
      flash.success(sameWire ? "Same wire returned — no duplicate created." : "Wire submitted for review.");
    },
    onError: (error) => {
      flash.error(error instanceof Error ? error.message : "Could not submit the wire.");
    },
  });

  const activeError =
    validationError ??
    (submitMutation.error instanceof Error
      ? submitMutation.error.message
      : vendorsQuery.error instanceof Error
        ? vendorsQuery.error.message
        : null);

  if (vendorsQuery.isPending) {
    return (
      <section className="grid gap-5 lg:grid-cols-[minmax(0,1.2fr)_minmax(16rem,0.8fr)]">
        <div className="rounded-sm bg-card p-5 shadow-slip ring-1 ring-line">
          <h2 className="text-lg font-semibold">Submit a wire</h2>
          <p className="mt-1 text-sm text-[#4C6578]">Surfaces after-hours and amount risk before you send.</p>
          <SubmitVendorsSkeleton />
        </div>
        <SubmitGuideSkeleton />
      </section>
    );
  }

  return (
    <section className="grid gap-5 lg:grid-cols-[minmax(0,1.2fr)_minmax(16rem,0.8fr)]">
      <form
        className="rounded-sm bg-card p-5 shadow-slip ring-1 ring-line"
        onSubmit={(event) => {
          event.preventDefault();
          if (persona.role !== "SUBMITTER") {
            setValidationError("Only a submitter can send a wire.");
            return;
          }
          setValidationError(null);
          submitMutation.mutate({ nextDraft: form, key: idempotencyKey, replay: false });
        }}
      >
        <h2 className="text-lg font-semibold">Submit a wire</h2>
        <p className="mt-1 text-sm text-[#4C6578]">Surfaces after-hours and amount risk before you send.</p>
        <label className="mt-4 block text-sm font-semibold" htmlFor="vendor">
          Beneficiary
        </label>
        <select
          id="vendor"
          className="mt-1 w-full min-w-0 max-w-full rounded-sm border border-line bg-white px-3 py-2 text-base"
          value={vendors.some((vendor) => vendor.vendorId === activeSelection) ? activeSelection : NEW_VENDOR}
          onChange={(event) => {
            const value = event.target.value;
            setSelection(value);
            if (value === NEW_VENDOR) {
              setDraft({ ...emptyDraft(), amount: form.amount });
            } else {
              const vendor = vendors.find((item) => item.vendorId === value);
              if (vendor) {
                setDraft({
                  vendorId: vendor.vendorId,
                  vendorName: vendor.legalName,
                  amount: form.amount,
                  currency: "USD",
                  routingNumber: vendor.verifiedRoutingNumber,
                  accountNumber: vendor.demoAccountNumber,
                });
              }
            }
          }}
        >
          {vendors.map((vendor) => (
            <option key={vendor.vendorId} value={vendor.vendorId}>
              {vendor.legalName}
            </option>
          ))}
          <option value={NEW_VENDOR}>New unlisted vendor</option>
        </select>

        <div className="mt-4">
          <FormField
            label="Legal name"
            value={form.vendorName}
            readOnly={activeSelection !== NEW_VENDOR}
            onChange={(vendorName) => setDraft({ ...form, vendorId: null, vendorName })}
          />
        </div>
        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          <FormField label="Amount" value={form.amount} inputMode="decimal" onChange={(amount) => setDraft({ ...form, amount })} />
          <FormField label="Currency" value={form.currency} onChange={(currency) => setDraft({ ...form, currency })} />
          <FormField
            label="Routing number"
            value={form.routingNumber}
            onChange={(routingNumber) => setDraft({ ...form, routingNumber })}
          />
          <FormField
            label="Account number"
            value={form.accountNumber}
            onChange={(accountNumber) => setDraft({ ...form, accountNumber })}
          />
        </div>
        <p
          className={`mt-3 text-sm text-hold ${bankEdited ? "" : "invisible"}`}
          aria-hidden={!bankEdited}
        >
          Edited bank details are scored as a change against the verified profile.
        </p>
        <p
          className={`mt-3 text-sm text-stamp ${activeError ? "" : "invisible"}`}
          role={activeError ? "alert" : undefined}
          aria-hidden={!activeError}
        >
          {activeError ?? "Only a submitter can send a wire."}
        </p>
        <div className="mt-4 flex flex-wrap gap-2">
          <button
            type="submit"
            disabled={submitMutation.isPending}
            className="min-w-[7.5rem] rounded-sm bg-fed px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
          >
            {submitMutation.isPending ? "Sending…" : "Submit wire"}
          </button>
          <button
            type="button"
            disabled={submitMutation.isPending || !lastDraft || !lastKey}
            className="rounded-sm bg-white px-4 py-2 text-sm font-semibold ring-1 ring-line disabled:text-[#8AA0B2]"
            onClick={() => lastDraft && lastKey && submitMutation.mutate({ nextDraft: lastDraft, key: lastKey, replay: true })}
          >
            Test duplicate submit
          </button>
        </div>
      </form>

      <SubmissionGuide
        persona={persona}
        result={result}
        duplicate={duplicate}
        amount={form.amount}
        bankEdited={bankEdited}
        isNewVendor={activeSelection === NEW_VENDOR}
        onOpenDossier={onOpenDossier}
      />
    </section>
  );
}
