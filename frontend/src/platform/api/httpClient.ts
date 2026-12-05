import type { Persona } from "../../shared/domain/types";
import { readSession } from "../auth/cognitoSession";

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
  }
}

type TenantIdSupplier = () => string;

let tenantIdSupplier: TenantIdSupplier = () => "northstar";

export function registerTenantIdSupplier(supplier: TenantIdSupplier): void {
  tenantIdSupplier = supplier;
}

function baseUrl(): string {
  const value = import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, "");
  if (!value) {
    throw new ApiError("Set VITE_API_BASE_URL to the api_url output from terraform apply.", 0);
  }
  return value;
}

export async function apiRequest<T>(persona: Persona, path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("x-tenant-id", tenantIdSupplier());
  const session = readSession();
  if (session?.accessToken) {
    headers.set("authorization", `Bearer ${session.accessToken}`);
  } else {
    headers.set("x-user-id", persona.userId);
    headers.set("x-user-role", persona.role);
  }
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
      message = `${response.status} ${response.statusText}`;
    }
    throw new ApiError(message, response.status);
  }
  return response.json() as Promise<T>;
}
