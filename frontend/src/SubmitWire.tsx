import { useEffect, useMemo, useRef, useState } from "react";
import { createTransfer } from "./api";
import { money } from "./eligibility";
import type { Persona, Transfer, Vendor, WireDraft } from "./types";

const NEW_VENDOR = "__new__";

type Props = {
  persona: Persona;
  vendors: Vendor[];
  onCreated: (transfer: Transfer) => void;
  onOpen: (id: string) => void;
};

const emptyDraft = (): WireDraft => ({
  vendorId: null,
  vendorName: "",
  amount: "",
  currency: "USD",
  routingNumber: "",
  accountNumber: "",
});

export function SubmitWire({ persona, vendors, onCreated, onOpen }: Props) {
  const [selection, setSelection] = useState(vendors[0]?.vendorId ?? NEW_VENDOR);
  const [draft, setDraft] = useState<WireDraft>(emptyDraft());
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [lastKey, setLastKey] = useState<string | null>(null);
  const [lastDraft, setLastDraft] = useState<WireDraft | null>(null);
  const [result, setResult] = useState<Transfer | null>(null);
  const [duplicate, setDuplicate] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const initialized = useRef(false);

  useEffect(() => {
    if (initialized.current || vendors.length === 0) {
      return;
    }
    initialized.current = true;
    const vendor = vendors[0];
    setSelection(vendor.vendorId);
    setDraft({
      vendorId: vendor.vendorId,
      vendorName: vendor.legalName,
      amount: "",
      currency: "USD",
      routingNumber: vendor.verifiedRoutingNumber,
      accountNumber: vendor.demoAccountNumber,
    });
  }, [vendors]);

  const selectedVendor = vendors.find((vendor) => vendor.vendorId === selection);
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

  async function submit(nextDraft: WireDraft, key: string, replay: boolean) {
    setPending(true);
    setError(null);
    try {
      const created = await createTransfer(persona, nextDraft, key);
      const sameWire = result?.transferId === created.transferId && replay;
      setResult(created);
      setDuplicate(sameWire || (replay && lastKey === key));
      setLastKey(key);
      setLastDraft(nextDraft);
      onCreated(created);
      if (!replay) {
        setIdempotencyKey(crypto.randomUUID());
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Submit failed.");
    } finally {
      setPending(false);
    }
  }

  return (
    <section className="grid gap-5 lg:grid-cols-[minmax(0,1.2fr)_minmax(16rem,0.8fr)]">
      <form
        className="rounded-sm bg-card p-5 shadow-slip ring-1 ring-line"
        onSubmit={(event) => {
          event.preventDefault();
          if (persona.role !== "SUBMITTER") {
            setError("Switch to Alice, the submitter, before sending a wire.");
            return;
          }
          void submit(form, idempotencyKey, false);
        }}
      >
        <h2 className="text-lg font-semibold">Submit a wire</h2>
        <label className="mt-4 block text-sm font-semibold" htmlFor="vendor">
          Beneficiary
        </label>
        <select
          id="vendor"
          className="mt-1 w-full rounded-sm border border-line bg-white px-3 py-2"
          value={vendors.some((vendor) => vendor.vendorId === selection) ? selection : NEW_VENDOR}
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

        {selection === NEW_VENDOR && (
          <Field label="Legal name" value={form.vendorName} onChange={(vendorName) => setDraft({ ...form, vendorId: null, vendorName })} />
        )}
        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          <Field label="Amount" value={form.amount} inputMode="decimal" onChange={(amount) => setDraft({ ...form, amount })} />
          <Field label="Currency" value={form.currency} onChange={(currency) => setDraft({ ...form, currency })} />
          <Field label="Routing number" value={form.routingNumber} onChange={(routingNumber) => setDraft({ ...form, routingNumber })} />
          <Field label="Account number" value={form.accountNumber} onChange={(accountNumber) => setDraft({ ...form, accountNumber })} />
        </div>
        {bankEdited && (
          <p className="mt-3 text-sm text-hold">Edited bank details are scored as a change against the verified profile.</p>
        )}
        <p className="mt-4 font-mono text-xs text-[#4C6578]">Idempotency key {idempotencyKey}</p>
        {error && (
          <p className="mt-3 text-sm text-stamp" role="alert">
            {error}
          </p>
        )}
        <div className="mt-4 flex flex-wrap gap-2">
          <button type="submit" disabled={pending} className="rounded-sm bg-fed px-4 py-2 text-sm font-semibold text-white disabled:opacity-60">
            {pending ? "Sending…" : "Submit wire"}
          </button>
          <button
            type="button"
            disabled={pending || !lastDraft || !lastKey}
            className="rounded-sm bg-white px-4 py-2 text-sm font-semibold ring-1 ring-line disabled:text-[#8AA0B2]"
            onClick={() => lastDraft && lastKey && void submit(lastDraft, lastKey, true)}
          >
            Test duplicate submit
          </button>
        </div>
      </form>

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
            <button type="button" className="mt-3 text-sm font-semibold text-fed" onClick={() => onOpen(result.transferId)}>
              Open the dossier
            </button>
          </div>
        )}
        {persona.role !== "SUBMITTER" && (
          <p className="mt-4 text-sm text-hold">You are signed in as {persona.name}. Only Alice can submit.</p>
        )}
      </aside>
    </section>
  );
}

function Field({
  label,
  value,
  onChange,
  inputMode,
}: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  inputMode?: "decimal" | "text";
}) {
  const id = label.toLowerCase().replace(/\s+/g, "-");
  return (
    <label className="block text-sm font-semibold" htmlFor={id}>
      {label}
      <input
        id={id}
        inputMode={inputMode}
        className="mt-1 w-full rounded-sm border border-line bg-white px-3 py-2 font-mono text-sm font-normal"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}
