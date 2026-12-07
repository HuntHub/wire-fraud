type FlashTone = "success" | "error";

export type FlashBannerProps = {
  tone: FlashTone;
  message: string;
  onDismiss?: () => void;
};

const TONE_CLASS: Record<FlashTone, string> = {
  success: "border-release bg-release text-white",
  error: "border-stamp bg-stamp text-white",
};

export function FlashBanner({ tone, message, onDismiss }: FlashBannerProps) {
  return (
    <div
      className={`flex items-start justify-between gap-3 border px-3 py-2 text-sm ${TONE_CLASS[tone]}`}
      role={tone === "error" ? "alert" : "status"}
    >
      <p className="min-w-0 flex-1">{message}</p>
      {onDismiss && (
        <button
          type="button"
          className="shrink-0 text-xs font-semibold uppercase tracking-wide opacity-70 hover:opacity-100"
          onClick={onDismiss}
          aria-label="Dismiss"
        >
          Dismiss
        </button>
      )}
    </div>
  );
}
