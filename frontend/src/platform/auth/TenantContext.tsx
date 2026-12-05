import { createContext, useContext, useEffect, useLayoutEffect, useState, type ReactNode } from "react";
import { registerTenantIdSupplier } from "../api/httpClient";
import { TENANTS, type Tenant } from "../../shared/domain/types";
import { useCognitoAuth } from "./CognitoAuthContext";
import { allowedTenantsFromSession } from "./cognitoSession";

type TenantContextValue = {
  tenant: Tenant;
  allowedTenants: Tenant[];
  setTenantId: (tenantId: string) => void;
};

const TenantContext = createContext<TenantContextValue | null>(null);

export function TenantProvider({ children }: { children: ReactNode }) {
  const cognito = useCognitoAuth();
  const allowedIds = allowedTenantsFromSession(cognito.session);
  const allowedTenants =
    allowedIds == null ? TENANTS : TENANTS.filter((candidate) => allowedIds.includes(candidate.id));
  const fallback = allowedTenants[0] ?? TENANTS[0];
  const [tenant, setTenant] = useState<Tenant>(fallback);

  // Layout effect so X-Tenant-Id is current before child useQuery fetch effects run.
  useLayoutEffect(() => {
    registerTenantIdSupplier(() => tenant.id);
  }, [tenant.id]);

  useEffect(() => {
    if (!allowedTenants.some((candidate) => candidate.id === tenant.id)) {
      setTenant(fallback);
    }
  }, [allowedTenants, fallback, tenant.id]);

  function setTenantId(tenantId: string) {
    const next = allowedTenants.find((candidate) => candidate.id === tenantId);
    if (next) {
      registerTenantIdSupplier(() => next.id);
      setTenant(next);
    }
  }

  return (
    <TenantContext.Provider value={{ tenant, allowedTenants, setTenantId }}>{children}</TenantContext.Provider>
  );
}

export function useTenant(): TenantContextValue {
  const context = useContext(TenantContext);
  if (!context) {
    throw new Error("useTenant must be used within TenantProvider.");
  }
  return context;
}
