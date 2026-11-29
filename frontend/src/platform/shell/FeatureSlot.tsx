import { lazy, Suspense, type ComponentType, type LazyExoticComponent } from "react";
import { useFeatureFlag } from "../flags/FlagContext";
import type { DeskSlotProps, FeatureName, VersionKey } from "./slotTypes";

type LazySlotComponent = LazyExoticComponent<ComponentType<DeskSlotProps>>;

const FEATURE_REGISTRY: Record<FeatureName, Partial<Record<VersionKey, LazySlotComponent>>> = {
  submit: {
    v1: lazy(() => import("../../features/submit/v1")),
  },
  queue: {
    v1: lazy(() => import("../../features/queue/v1")),
  },
  dossier: {
    v1: lazy(() => import("../../features/dossier/v1")),
  },
};

type FeatureSlotProps = DeskSlotProps & {
  feature: FeatureName;
  flagKey?: string;
};

export function FeatureSlot({
  feature,
  flagKey,
  selectedTransferId,
  onStageTransfer,
  onOpenDossier,
}: FeatureSlotProps) {
  const isV2Enabled = useFeatureFlag(flagKey ?? `${feature}.v2`);
  const versions = FEATURE_REGISTRY[feature];
  const activeVersion: VersionKey = isV2Enabled && versions.v2 ? "v2" : "v1";
  const ActiveFeature = versions[activeVersion];

  if (!ActiveFeature) {
    return <p className="text-sm">Feature slice unavailable.</p>;
  }

  return (
    <Suspense fallback={<p className="text-sm">Loading desk slice…</p>}>
      <ActiveFeature
        selectedTransferId={selectedTransferId}
        onStageTransfer={onStageTransfer}
        onOpenDossier={onOpenDossier}
      />
    </Suspense>
  );
}
