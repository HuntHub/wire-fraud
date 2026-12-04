import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { registerTenantIdSupplier } from "../api/httpClient";
import { TENANTS, type Tenant } from "../../shared/domain/types";

type TenantContextValue = {
  tenant: Tenant;
  setTenantId: (tenantId: string) => void;
};

const TenantContext = createContext<TenantContextValue | null>(null);

export function TenantProvider({ children }: { children: ReactNode }) {
  const [tenant, setTenant] = useState<Tenant>(TENANTS[0]);

  useEffect(() => {
    registerTenantIdSupplier(() => tenant.id);
  }, [tenant.id]);

  function setTenantId(tenantId: string) {
    const next = TENANTS.find((candidate) => candidate.id === tenantId);
    if (next) {
      setTenant(next);
    }
  }

  return (
    <TenantContext.Provider value={{ tenant, setTenantId }}>{children}</TenantContext.Provider>
  );
}

export function useTenant(): TenantContextValue {
  const context = useContext(TenantContext);
  if (!context) {
    throw new Error("useTenant must be used within TenantProvider.");
  }
  return context;
}