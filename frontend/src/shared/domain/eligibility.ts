import type { Gate, Persona, Transfer } from "./types";

export function roleLabel(role: string): string {
  return role
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}

export function gateBlockReason(persona: Persona, transfer: Transfer, gate: Gate): string | null {
  if (gate.status !== "PENDING") {
    return "This gate is already closed.";
  }
  if (persona.userId === transfer.submittedBy) {
    return "You submitted this wire, so you cannot sign it.";
  }
  if (transfer.gates.some((other) => other !== gate && other.slot !== gate.slot && other.resolvedBy === persona.userId)) {
    return "You already signed another gate on this wire.";
  }
  if (persona.role !== gate.requiredRole) {
    return `This gate needs a ${roleLabel(gate.requiredRole)}.`;
  }
  return null;
}

export function money(amount: string | number, currency: string): string {
  const value = typeof amount === "number" ? amount : Number(amount);
  return new Intl.NumberFormat("en-US", { style: "currency", currency, minimumFractionDigits: 2 }).format(value);
}

export function shortHash(hash: string): string {
  if (hash.length <= 18) {
    return hash;
  }
  return `${hash.slice(0, 8)}…${hash.slice(-8)}`;
}
