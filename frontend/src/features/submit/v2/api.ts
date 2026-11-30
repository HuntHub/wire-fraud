import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Transfer, Vendor, WireDraft } from "../../../shared/domain/types";

export function seedVendors(persona: Persona): Promise<Vendor[]> {
  return apiRequest(persona, "/api/v1/vendors/seed", { method: "POST" });
}

export function createTransfer(
  persona: Persona,
  draft: WireDraft,
  idempotencyKey: string,
): Promise<Transfer> {
  return apiRequest(persona, "/api/v1/transfers", {
    method: "POST",
    headers: { "idempotency-key": idempotencyKey },
    body: JSON.stringify({
      vendorId: draft.vendorId,
      vendorName: draft.vendorName,
      amount: draft.amount,
      currency: draft.currency,
      routingNumber: draft.routingNumber,
      accountNumber: draft.accountNumber,
    }),
  });
}
