export type FeatureName = string;
export type VersionKey = `v${number}`;

export type DeskSlotProps = {
  selectedTransferId: string | null;
  onStageTransfer: (transferId: string) => void;
  onOpenDossier: (transferId: string) => void;
};
