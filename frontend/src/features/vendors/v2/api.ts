import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Vendor } from "../../../shared/domain/types";

export type VendorWriteBody = {
  vendorId?: string;
  legalName: string;
  verifiedRoutingNumber: string;
  accountNumber: string;
  verifiedCallbackPhone: string;
  callbackContactName: string;
};

export function listVendors(persona: Persona): Promise<Vendor[]> {
  return apiRequest(persona, "/api/v2/vendors/seed", { method: "POST" });
}

export function createVendor(persona: Persona, body: VendorWriteBody): Promise<Vendor> {
  return apiRequest(persona, "/api/v2/vendors", {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function updateVendor(persona: Persona, vendorId: string, body: VendorWriteBody): Promise<Vendor> {
  return apiRequest(persona, `/api/v2/vendors/${encodeURIComponent(vendorId)}`, {
    method: "PUT",
    body: JSON.stringify(body),
  });
}

export function deactivateVendor(persona: Persona, vendorId: string): Promise<Vendor> {
  return apiRequest(persona, `/api/v2/vendors/${encodeURIComponent(vendorId)}`, {
    method: "DELETE",
  });
}
