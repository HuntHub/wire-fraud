/** Widest desk status label; keeps stamp geometry stable across workflow states. */
const STAMP_SLOT = "APPROVED FOR RELEASE";

export function StatusStamp({ status }: { status: string }) {
  const tone =
    status === "APPROVED_FOR_RELEASE"
      ? "border-release text-release"
      : status === "REJECTED" || status === "EXPIRED" || status === "QUARANTINED"
        ? "border-stamp text-stamp"
        : status.startsWith("PENDING")
          ? "border-hold text-hold"
          : "border-fed text-fed";
  const label = status.replaceAll("_", " ");
  return (
    <span
      className={`relative inline-flex max-w-full shrink-0 items-center justify-center border-2 px-2 py-1 font-mono text-[10px] font-medium leading-tight tracking-wide sm:text-[11px] sm:tracking-[0.12em] ${tone}`}
    >
      <span className="invisible whitespace-nowrap" aria-hidden="true">
        {STAMP_SLOT}
      </span>
      <span className="absolute inset-x-2 text-center whitespace-nowrap">{label}</span>
    </span>
  );
}
