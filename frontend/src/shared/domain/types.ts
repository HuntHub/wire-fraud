export type Role = "SUBMITTER" | "CALLBACK_OFFICER" | "FINANCE_MANAGER" | "CONTROLLER" | "VP_FINANCE";

export type Tenant = {
  id: string;
  name: string;
};

export const TENANTS: Tenant[] = [
  { id: "northstar", name: "Northstar Capital" },
  { id: "harbor", name: "Harbor Fund" },
];

export type Persona = {
  userId: string;
  name: string;
  role: Role;
  duty: string;
};

export const PERSONAS: Persona[] = [
  { userId: "alice", name: "Alice", role: "SUBMITTER", duty: "Submits wires" },
  { userId: "bob", name: "Bob", role: "CALLBACK_OFFICER", duty: "Calls the number on file" },
  { userId: "carol", name: "Carol", role: "FINANCE_MANAGER", duty: "First signature" },
  { userId: "dave", name: "Dave", role: "CONTROLLER", duty: "Controller signature" },
  { userId: "eve", name: "Eve", role: "VP_FINANCE", duty: "High-risk second signature" },
];

export type Vendor = {
  vendorId: string;
  legalName: string;
  verifiedRoutingNumber: string;
  demoAccountNumber: string;
  verifiedCallbackPhone: string;
  callbackContactName: string;
  lastVerifiedAt: string;
  active?: boolean;
};

export type Gate = {
  gateType: "CALLBACK" | "APPROVAL";
  slot: string;
  requiredRole: Role;
  status: "PENDING" | "APPROVED" | "REJECTED" | "EXPIRED" | "VOIDED";
  resolvedBy?: string;
  resolvedAt?: string;
  notes?: string;
};

export type AuditEvent = {
  eventId: string;
  eventType: string;
  actorId: string;
  actorRole: string;
  previousStatus: string;
  newStatus: string;
  notes?: string;
  prevEventHash: string;
  currentHash: string;
  timestamp: string;
};

export type Transfer = {
  transferId: string;
  vendorId?: string;
  vendorName: string;
  amount: string | number;
  currency: string;
  routingNumber: string;
  accountNumberMasked: string;
  submittedBy: string;
  status: string;
  riskScore: number;
  riskFlags: string[];
  approvalTier?: string;
  requiresCallback: boolean;
  createdAt: string;
  updatedAt: string;
  verifiedCallbackPhone?: string;
  callbackContactName?: string;
  gates: Gate[];
  events: AuditEvent[];
  hashChainValid?: boolean;
};

export type WireDraft = {
  vendorId: string | null;
  vendorName: string;
  amount: string;
  currency: string;
  routingNumber: string;
  accountNumber: string;
};
