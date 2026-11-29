import { createContext, useContext, useMemo, type ReactNode } from "react";

const FlagContext = createContext<ReadonlySet<string>>(new Set());

function resolveEnabledFlags(): ReadonlySet<string> {
  const flags = new Set<string>();
  const envRaw = import.meta.env.VITE_FEATURE_FLAGS as string | undefined;
  if (envRaw) {
    for (const item of envRaw.split(",")) {
      const trimmed = item.trim();
      if (trimmed) flags.add(trimmed);
    }
  }
  if (typeof window !== "undefined") {
    const queryRaw = new URLSearchParams(window.location.search).get("flags");
    if (queryRaw) {
      for (const item of queryRaw.split(",")) {
        const trimmed = item.trim();
        if (trimmed) flags.add(trimmed);
      }
    }
  }
  return flags;
}

export function FlagProvider({ children }: { children: ReactNode }) {
  const enabled = useMemo(() => resolveEnabledFlags(), []);
  return <FlagContext.Provider value={enabled}>{children}</FlagContext.Provider>;
}

export function useFeatureFlag(flagKey: string): boolean {
  return useContext(FlagContext).has(flagKey);
}
