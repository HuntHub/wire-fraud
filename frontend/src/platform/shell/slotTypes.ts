export type FeatureName = "submit" | "queue" | "dossier";
export type VersionKey = "v1" | "v2";

export type DeskSlotProps = {
  selectedTransferId: string | null;
  onStageTransfer: (transferId: string) => void;
  onOpenDossier: (transferId: string) => void;
};
