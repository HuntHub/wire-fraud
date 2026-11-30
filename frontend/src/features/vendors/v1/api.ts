import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Vendor } from "../../../shared/domain/types";

export function listVendors(persona: Persona): Promise<Vendor[]> {
  return apiRequest(persona, "/api/v2/vendors/seed", { method: "POST" });
}
