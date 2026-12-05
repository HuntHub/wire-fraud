import { apiRequest } from "../../../platform/api/httpClient";
import type { Persona, Transfer } from "../../../shared/domain/types";

export function getTransfer(persona: Persona, id: string): Promise<Transfer> {
  return apiRequest(persona, `/api/v2/transfers/${id}`);
}

export function decideGate(
  persona: Persona,
  transferId: string,
  gateType: string,
  slot: string,
  decision: "APPROVE" | "REJECT",
  notes: string,
): Promise<Transfer> {
  return apiRequest(persona, `/api/v2/transfers/${transferId}/gates/${gateType}/${slot}/decision`, {
    method: "POST",
    body: JSON.stringify({ decision, notes }),
  });
}
