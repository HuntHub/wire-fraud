import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { usePersona } from "../../../platform/auth/PersonaContext";
import { useTenant } from "../../../platform/auth/TenantContext";
import { useFlash } from "../../../platform/feedback/FlashContext";
import { RequireRole } from "../../../platform/rbac/RequireRole";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import type { Vendor } from "../../../shared/domain/types";
import { FormField } from "../../../shared/ui/FormField";
import { VendorsListSkeleton } from "../../../shared/ui/Skeleton";
import {
  createVendor,
  deactivateVendor,
  listVendors,
  updateVendor,
  type VendorWriteBody,
} from "./api";

const EMPTY_FORM: VendorWriteBody = {
  vendorId: "",
  legalName: "",
  verifiedRoutingNumber: "",
  accountNumber: "",
  verifiedCallbackPhone: "",
  callbackContactName: "",
};

export default function VendorsDirectoryV2(props: DeskSlotProps) {
  void props;
  const { persona } = usePersona();
  const { tenant } = useTenant();
  const flash = useFlash();
  const queryClient = useQueryClient();
  const [form, setForm] = useState<VendorWriteBody>(EMPTY_FORM);
  const [editingId, setEditingId] = useState<string | null>(null);

  const vendorsQuery = useQuery({
    queryKey: ["vendors-directory", tenant.id, persona.userId, persona.role],
    queryFn: () => listVendors(persona),
  });

  const saveMutation = useMutation({
    mutationFn: async () => {
      if (editingId) {
        return updateVendor(persona, editingId, form);
      }
      return createVendor(persona, form);
    },
    onSuccess: async () => {
      const wasEdit = editingId != null;
      setForm(EMPTY_FORM);
      setEditingId(null);
      await queryClient.invalidateQueries({ queryKey: ["vendors-directory", tenant.id] });
      flash.success(wasEdit ? "Vendor updated." : "Vendor added.");
    },
    onError: (error) => {
      flash.error(error instanceof Error ? error.message : "Could not save the vendor.");
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: (vendorId: string) => deactivateVendor(persona, vendorId),
    onSuccess: async () => {
      if (editingId) {
        setEditingId(null);
        setForm(EMPTY_FORM);
      }
      await queryClient.invalidateQueries({ queryKey: ["vendors-directory", tenant.id] });
      flash.success("Vendor deactivated.");
    },
    onError: (error) => {
      flash.error(error instanceof Error ? error.message : "Could not deactivate the vendor.");
    },
  });

  const vendors = vendorsQuery.data ?? [];
  const error = vendorsQuery.error instanceof Error ? vendorsQuery.error.message : null;
  const saveError = saveMutation.error instanceof Error ? saveMutation.error.message : null;
  const deactivateError =
    deactivateMutation.error instanceof Error ? deactivateMutation.error.message : null;

  function beginEdit(vendor: Vendor) {
    setEditingId(vendor.vendorId);
    setForm({
      vendorId: vendor.vendorId,
      legalName: vendor.legalName,
      verifiedRoutingNumber: vendor.verifiedRoutingNumber,
      accountNumber: vendor.demoAccountNumber,
      verifiedCallbackPhone: vendor.verifiedCallbackPhone,
      callbackContactName: vendor.callbackContactName,
    });
  }

  return (
    <section className="space-y-4">
      <div>
        <h2 className="text-lg font-semibold">Vendor directory</h2>
        <p className="mt-1 text-sm text-[#4C6578]">
          Tenant-scoped beneficiary masters. Finance roles can create, edit, and deactivate; deactivated
          vendors leave the picker but remain resolvable for in-flight wires.
        </p>
      </div>
      {error && (
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {error}
        </p>
      )}
      {deactivateError && (
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {deactivateError}
        </p>
      )}
      {vendorsQuery.isPending ? (
        <VendorsListSkeleton />
      ) : (
        <ul className="divide-y divide-line rounded-sm bg-card ring-1 ring-line">
          {vendors.map((vendor) => (
            <li
              key={vendor.vendorId}
              className="grid min-w-0 gap-2 px-4 py-3 sm:grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)_auto]"
            >
              <div className="min-w-0">
                <p className="font-semibold break-words">{vendor.legalName}</p>
                <p className="font-mono text-xs break-all text-[#4C6578]">{vendor.vendorId}</p>
              </div>
              <div className="min-w-0 text-sm text-[#314556]">
                <p className="break-words">{vendor.callbackContactName}</p>
                <p className="font-mono text-xs break-all">{vendor.verifiedCallbackPhone}</p>
              </div>
              <div className="flex min-w-0 flex-col gap-1.5 sm:items-end">
                <p className="font-mono text-xs text-[#4C6578]">ABA {vendor.verifiedRoutingNumber}</p>
                <div className="flex min-h-[1.25rem] flex-wrap gap-x-3 gap-y-1">
                  <RequireRole
                    allow={["FINANCE_MANAGER", "CONTROLLER"]}
                    fallback={
                      <>
                        <span className="invisible text-sm font-semibold">Edit</span>
                        <span className="invisible text-sm font-semibold">Deactivate</span>
                      </>
                    }
                  >
                    <button
                      type="button"
                      className="text-sm font-semibold text-fed underline"
                      onClick={() => beginEdit(vendor)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="text-sm font-semibold text-stamp underline disabled:opacity-60"
                      disabled={deactivateMutation.isPending}
                      onClick={() => deactivateMutation.mutate(vendor.vendorId)}
                    >
                      Deactivate
                    </button>
                  </RequireRole>
                </div>
              </div>
            </li>
          ))}
          {vendors.length === 0 && !error && (
            <li className="px-4 py-3 text-sm">No vendors in the directory.</li>
          )}
        </ul>
      )}

      <RequireRole
        allow={["FINANCE_MANAGER", "CONTROLLER"]}
        fallback={<p className="text-sm text-[#4C6578]">Vendor edits require a finance manager or controller.</p>}
      >
        <form
          className="space-y-3 rounded-sm bg-card p-4 ring-1 ring-line"
          onSubmit={(event) => {
            event.preventDefault();
            saveMutation.mutate();
          }}
        >
          <h3 className="text-sm font-semibold">{editingId ? `Edit ${editingId}` : "Create vendor"}</h3>
          <FormField
            label="Vendor id"
            value={form.vendorId ?? ""}
            readOnly={Boolean(editingId)}
            onChange={(vendorId) => setForm({ ...form, vendorId })}
          />
          <FormField label="Legal name" value={form.legalName} onChange={(legalName) => setForm({ ...form, legalName })} />
          <FormField
            label="Routing number"
            value={form.verifiedRoutingNumber}
            onChange={(verifiedRoutingNumber) => setForm({ ...form, verifiedRoutingNumber })}
          />
          <FormField
            label="Account number"
            value={form.accountNumber}
            onChange={(accountNumber) => setForm({ ...form, accountNumber })}
          />
          <FormField
            label="Callback phone"
            value={form.verifiedCallbackPhone}
            onChange={(verifiedCallbackPhone) => setForm({ ...form, verifiedCallbackPhone })}
          />
          <FormField
            label="Callback contact"
            value={form.callbackContactName}
            onChange={(callbackContactName) => setForm({ ...form, callbackContactName })}
          />
          {saveError && (
            <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
              {saveError}
            </p>
          )}
          <div className="flex flex-wrap gap-2">
            <button
              type="submit"
              className="min-w-[8.5rem] rounded-sm bg-fed px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
              disabled={saveMutation.isPending}
            >
              {editingId ? "Save changes" : "Create vendor"}
            </button>
            <button
              type="button"
              className={`rounded-sm border border-line px-4 py-2 text-sm ${editingId ? "" : "invisible"}`}
              disabled={!editingId}
              tabIndex={editingId ? 0 : -1}
              aria-hidden={!editingId}
              onClick={() => {
                setEditingId(null);
                setForm(EMPTY_FORM);
              }}
            >
              Cancel
            </button>
          </div>
        </form>
      </RequireRole>
    </section>
  );
}
