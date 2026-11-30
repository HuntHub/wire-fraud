import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Transfer } from "../../../shared/domain/types";

export function listTransfers(persona: Persona): Promise<Transfer[]> {
  return apiRequest(persona, "/api/v1/transfers");
}

export function decideGateInline(
  persona: Persona,
  transferId: string,
  gateType: string,
  slot: string,
  decision: "APPROVE" | "REJECT",
  notes: string,
): Promise<Transfer> {
  return apiRequest(persona, `/api/v1/transfers/${transferId}/gates/${gateType}/${slot}/decision`, {
    method: "POST",
    body: JSON.stringify({ decision, notes }),
  });
}
