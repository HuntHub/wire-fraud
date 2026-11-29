import type { Persona, Transfer, Vendor, WireDraft } from "./types";

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
  }
}

function baseUrl(): string {
  const value = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, "");
  if (!value) {
    throw new ApiError("Set VITE_API_BASE_URL to the api_url output from terraform apply.", 0);
  }
  return value;
}

async function request<T>(persona: Persona, path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("x-user-id", persona.userId);
  headers.set("x-user-role", persona.role);
  if (init.body) {
    headers.set("content-type", "application/json");
  }
  const response = await fetch(`${baseUrl()}${path}`, { ...init, headers });
  if (!response.ok) {
    let message = `${response.status} ${response.statusText}`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) {
        message = body.message;
      }
    } catch {
      // The status line is the message when the body is not JSON.
    }
    throw new ApiError(message, response.status);
  }
  return response.json() as Promise<T>;
}

export function seedVendors(persona: Persona): Promise<Vendor[]> {
  return request(persona, "/api/v1/vendors/seed", { method: "POST" });
}

export function listTransfers(persona: Persona): Promise<Transfer[]> {
  return request(persona, "/api/v1/transfers");
}

export function getTransfer(persona: Persona, id: string): Promise<Transfer> {
  return request(persona, `/api/v1/transfers/${id}`);
}

export function createTransfer(persona: Persona, draft: WireDraft, idempotencyKey: string): Promise<Transfer> {
  return request(persona, "/api/v1/transfers", {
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

export function decideGate(
  persona: Persona,
  transferId: string,
  gateType: string,
  slot: string,
  decision: "APPROVE" | "REJECT",
  notes: string,
): Promise<Transfer> {
  return request(persona, `/api/v1/transfers/${transferId}/gates/${gateType}/${slot}/decision`, {
    method: "POST",
    body: JSON.stringify({ decision, notes }),
  });
}
