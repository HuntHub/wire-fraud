import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Transfer } from "../../../shared/domain/types";

export function listTransfers(persona: Persona): Promise<Transfer[]> {
  return apiRequest(persona, "/api/v1/transfers");
}
