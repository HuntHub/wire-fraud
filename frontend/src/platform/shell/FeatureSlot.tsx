import { lazy, Suspense, type ComponentType, type LazyExoticComponent } from "react";
import { DeskSliceFallback } from "../../shared/ui/Skeleton";
import { normalizeFlagKey, useActiveFlags } from "../flags/FlagContext";
import type { DeskSlotProps, FeatureName, VersionKey } from "./slotTypes";

type SliceModule = { default: ComponentType<DeskSlotProps> };
type LazySlotComponent = LazyExoticComponent<ComponentType<DeskSlotProps>>;

const SLICE_LOADERS = import.meta.glob<SliceModule>("../../features/*/*/index.tsx");

function versionNumber(version: VersionKey): number {
  return Number.parseInt(version.slice(1), 10);
}

function isVersionKey(raw: string): raw is VersionKey {
  return /^v[0-9]+$/.test(raw);
}

function buildFeatureRegistry(): Map<FeatureName, Map<VersionKey, LazySlotComponent>> {
  const grouped = new Map<FeatureName, Array<[VersionKey, LazySlotComponent]>>();

  for (const [modulePath, loader] of Object.entries(SLICE_LOADERS)) {
    const match = /^\.\.\/\.\.\/features\/([^/]+)\/(v[0-9]+)\/index\.tsx$/.exec(modulePath);
    if (!match) continue;
    const [, feature, rawVersion] = match;
    if (!isVersionKey(rawVersion)) continue;

    const list = grouped.get(feature) ?? [];
    list.push([rawVersion, lazy(loader)]);
    grouped.set(feature, list);
  }

  const registry = new Map<FeatureName, Map<VersionKey, LazySlotComponent>>();
  for (const [feature, entries] of grouped.entries()) {
    entries.sort((left, right) => versionNumber(left[0]) - versionNumber(right[0]));
    registry.set(feature, new Map(entries));
  }
  return registry;
}

const FEATURE_REGISTRY = buildFeatureRegistry();

export function listRegisteredFeatures(): ReadonlyArray<{
  feature: FeatureName;
  versions: ReadonlyArray<VersionKey>;
}> {
  return Array.from(FEATURE_REGISTRY.entries()).map(([feature, versionMap]) => ({
    feature,
    versions: Array.from(versionMap.keys()),
  }));
}

export function resolveFeatureVersion(
  feature: FeatureName,
  versions: ReadonlyArray<VersionKey>,
  activeFlags: ReadonlySet<string>,
): VersionKey | null {
  if (versions.length === 0) return null;
  for (let index = versions.length - 1; index >= 1; index -= 1) {
    const candidate = versions[index];
    const flagName = normalizeFlagKey(`${feature}_${candidate}`);
    if (activeFlags.has(flagName)) {
      return candidate;
    }
  }
  return versions[0];
}

type FeatureSlotProps = DeskSlotProps & {
  feature: FeatureName;
};

export function FeatureSlot({
  feature,
  selectedTransferId,
  onStageTransfer,
  onOpenDossier,
}: FeatureSlotProps) {
  const activeFlags = useActiveFlags();
  const versionMap = FEATURE_REGISTRY.get(feature);
  const versions = versionMap ? Array.from(versionMap.keys()) : [];
  const activeVersion = resolveFeatureVersion(feature, versions, activeFlags);
  const ActiveFeature = activeVersion && versionMap ? versionMap.get(activeVersion) : undefined;

  if (!ActiveFeature) {
    return <p className="text-sm">Feature slice unavailable.</p>;
  }

  return (
    <Suspense fallback={<DeskSliceFallback />}>
      <ActiveFeature
        selectedTransferId={selectedTransferId}
        onStageTransfer={onStageTransfer}
        onOpenDossier={onOpenDossier}
      />
    </Suspense>
  );
}
