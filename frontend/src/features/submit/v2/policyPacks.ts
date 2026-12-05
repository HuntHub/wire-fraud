/** Mirrors backend transfers/v2 TenantPolicyPacks thresholds (dollars). */
export type PolicyPack = {
  highValue: number;
  mediumValue: number;
};

const NORTHSTAR: PolicyPack = { highValue: 100_000, mediumValue: 20_000 };
const HARBOR: PolicyPack = { highValue: 50_000, mediumValue: 10_000 };

export function policyPackFor(tenantId: string): PolicyPack {
  if (tenantId === "harbor") {
    return HARBOR;
  }
  return NORTHSTAR;
}
