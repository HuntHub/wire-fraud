import type { ReactNode } from "react";
import type { Role } from "../../shared/domain/types";
import { usePersona } from "../auth/PersonaContext";

type RequireRoleProps = {
  allow: readonly Role[];
  fallback?: ReactNode;
  children: ReactNode;
};

export function RequireRole({ allow, fallback = null, children }: RequireRoleProps) {
  const { persona } = usePersona();
  if (!allow.includes(persona.role)) {
    return <>{fallback}</>;
  }
  return <>{children}</>;
}
