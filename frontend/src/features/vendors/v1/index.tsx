import { useQuery } from "@tanstack/react-query";
import { usePersona } from "../../../platform/auth/PersonaContext";
import { useTenant } from "../../../platform/auth/TenantContext";
import type { DeskSlotProps } from "../../../platform/shell/slotTypes";
import { VendorsListSkeleton } from "../../../shared/ui/Skeleton";
import { listVendors } from "./api";

export default function VendorsDirectoryV1(props: DeskSlotProps) {
  void props;
  const { persona } = usePersona();
  const { tenant } = useTenant();
  const vendorsQuery = useQuery({
    queryKey: ["vendors-directory", tenant.id, persona.userId, persona.role],
    queryFn: () => listVendors(persona),
  });

  const vendors = vendorsQuery.data ?? [];
  const error = vendorsQuery.error instanceof Error ? vendorsQuery.error.message : null;

  return (
    <section className="space-y-4">
      <div>
        <h2 className="text-lg font-semibold">Vendor directory</h2>
        <p className="mt-1 text-sm text-[#4C6578]">
          Read-only desk view of seeded beneficiaries (API v2, includes Harbor Custody).
        </p>
      </div>
      {error && (
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {error}
        </p>
      )}
      {vendorsQuery.isPending ? (
        <VendorsListSkeleton />
      ) : (
        <ul className="divide-y divide-line rounded-sm bg-card ring-1 ring-line">
          {vendors.map((vendor) => (
            <li key={vendor.vendorId} className="grid gap-1 px-4 py-3 sm:grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)_auto]">
              <div>
                <p className="font-semibold">{vendor.legalName}</p>
                <p className="font-mono text-xs text-[#4C6578]">{vendor.vendorId}</p>
              </div>
              <div className="text-sm text-[#314556]">
                <p>{vendor.callbackContactName}</p>
                <p className="font-mono text-xs">{vendor.verifiedCallbackPhone}</p>
              </div>
              <p className="font-mono text-xs text-[#4C6578]">ABA {vendor.verifiedRoutingNumber}</p>
            </li>
          ))}
          {vendors.length === 0 && !error && (
            <li className="px-4 py-3 text-sm">No vendors in the directory.</li>
          )}
        </ul>
      )}
    </section>
  );
}
