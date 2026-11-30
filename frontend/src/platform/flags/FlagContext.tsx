import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from "react";

export function normalizeFlagKey(key: string): string {
  return key.trim().toLowerCase().replaceAll(".", "_");
}

function readInitialFlags(): Set<string> {
  const flags = new Set<string>();
  const envRaw = import.meta.env.VITE_FEATURE_FLAGS;
  if (envRaw) {
    for (const item of envRaw.split(",")) {
      const normalized = normalizeFlagKey(item);
      if (normalized) flags.add(normalized);
    }
  }
  if (typeof window !== "undefined") {
    const queryRaw = new URLSearchParams(window.location.search).get("flags");
    if (queryRaw) {
      for (const item of queryRaw.split(",")) {
        const normalized = normalizeFlagKey(item);
        if (normalized) flags.add(normalized);
      }
    }
  }
  return flags;
}

function syncUrlFlags(next: ReadonlySet<string>) {
  if (typeof window === "undefined") return;
  const url = new URL(window.location.href);
  if (next.size === 0) {
    url.searchParams.delete("flags");
  } else {
    url.searchParams.set("flags", Array.from(next).sort().join(","));
  }
  window.history.replaceState({}, "", url);
}

type FlagContextValue = {
  flags: ReadonlySet<string>;
  toggleFlag: (flagKey: string) => void;
  selectFeatureVersionFlag: (feature: string, flagKey: string | null) => void;
};

const FlagContext = createContext<FlagContextValue>({
  flags: new Set(),
  toggleFlag: () => {},
  selectFeatureVersionFlag: () => {},
});

export function FlagProvider({ children }: { children: ReactNode }) {
  const [flags, setFlags] = useState<ReadonlySet<string>>(() => readInitialFlags());

  const toggleFlag = useCallback((flagKey: string) => {
    const normalized = normalizeFlagKey(flagKey);
    setFlags((prev) => {
      const next = new Set(prev);
      if (next.has(normalized)) {
        next.delete(normalized);
      } else {
        next.add(normalized);
      }
      syncUrlFlags(next);
      return next;
    });
  }, []);

  const selectFeatureVersionFlag = useCallback((feature: string, flagKey: string | null) => {
    const prefix = `${normalizeFlagKey(feature)}_v`;
    setFlags((prev) => {
      const next = new Set<string>();
      for (const existing of prev) {
        if (!existing.startsWith(prefix)) {
          next.add(existing);
        }
      }
      if (flagKey) {
        next.add(normalizeFlagKey(flagKey));
      }
      syncUrlFlags(next);
      return next;
    });
  }, []);

  const value = useMemo(
    () => ({ flags, toggleFlag, selectFeatureVersionFlag }),
    [flags, toggleFlag, selectFeatureVersionFlag],
  );
  return <FlagContext.Provider value={value}>{children}</FlagContext.Provider>;
}

export function useActiveFlags(): ReadonlySet<string> {
  return useContext(FlagContext).flags;
}

export function useFeatureFlag(flagKey: string): boolean {
  return useContext(FlagContext).flags.has(normalizeFlagKey(flagKey));
}

export function useFeatureVersionSelector(): (feature: string, flagKey: string | null) => void {
  return useContext(FlagContext).selectFeatureVersionFlag;
}
