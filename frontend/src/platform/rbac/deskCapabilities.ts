import type { Role } from "../../shared/domain/types";
import type { FeatureName } from "../shell/slotTypes";

/** Desk chrome capabilities — progressive disclosure only; API remains authoritative. */
export type DeskCapability = "submit" | "queue" | "dossier" | "vendors";

const FEATURE_CAPABILITY: Readonly<Record<string, DeskCapability>> = {
  submit: "submit",
  queue: "queue",
  dossier: "dossier",
  vendors: "vendors",
};

const ROLE_CAPABILITIES: Readonly<Record<Role, ReadonlySet<DeskCapability>>> = {
  SUBMITTER: new Set(["submit", "queue", "dossier"]),
  CALLBACK_OFFICER: new Set(["queue", "dossier"]),
  FINANCE_MANAGER: new Set(["queue", "dossier", "vendors"]),
  CONTROLLER: new Set(["queue", "dossier", "vendors"]),
  VP_FINANCE: new Set(["queue", "dossier"]),
};

export function capabilitiesForRole(role: Role): ReadonlySet<DeskCapability> {
  return ROLE_CAPABILITIES[role];
}

export function canAccessFeature(role: Role, feature: FeatureName): boolean {
  const capability = FEATURE_CAPABILITY[feature];
  if (!capability) {
    return false;
  }
  return ROLE_CAPABILITIES[role].has(capability);
}

export function defaultFeatureForRole(role: Role): FeatureName {
  return ROLE_CAPABILITIES[role].has("submit") ? "submit" : "queue";
}
