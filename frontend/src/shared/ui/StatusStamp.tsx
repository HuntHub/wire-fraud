export function StatusStamp({ status }: { status: string }) {
  const tone =
    status === "APPROVED_FOR_RELEASE"
      ? "border-release text-release"
      : status === "REJECTED" || status === "EXPIRED" || status === "QUARANTINED"
        ? "border-stamp text-stamp"
        : status.startsWith("PENDING")
          ? "border-hold text-hold"
          : "border-fed text-fed";
  return (
    <span className={`border-2 px-2 py-1 font-mono text-[11px] font-medium tracking-[0.14em] ${tone}`}>
      {status.replaceAll("_", " ")}
    </span>
  );
}
