const STATUSES = [
  "ALL",
  "INITIATED",
  "SCREENING",
  "PENDING_CALLBACK",
  "PENDING_APPROVAL",
  "APPROVED_FOR_RELEASE",
  "REJECTED",
  "EXPIRED",
  "QUARANTINED",
];

type QueueFilterBarProps = {
  status: string;
  query: string;
  onStatusChange: (status: string) => void;
  onQueryChange: (query: string) => void;
};

export function QueueFilterBar({ status, query, onStatusChange, onQueryChange }: QueueFilterBarProps) {
  return (
    <div className="flex flex-col gap-3 sm:flex-row">
      <label className="text-sm font-semibold" htmlFor="status-filter">
        Status
        <select
          id="status-filter"
          className="mt-1 block rounded-sm border border-line bg-white px-3 py-2 font-normal"
          value={status}
          onChange={(event) => onStatusChange(event.target.value)}
        >
          {STATUSES.map((item) => (
            <option key={item} value={item}>
              {item === "ALL" ? "All statuses" : item.replaceAll("_", " ")}
            </option>
          ))}
        </select>
      </label>
      <label className="text-sm font-semibold sm:flex-1" htmlFor="queue-search">
        Find
        <input
          id="queue-search"
          className="mt-1 block w-full rounded-sm border border-line bg-white px-3 py-2 font-normal"
          placeholder="Vendor or wire id"
          value={query}
          onChange={(event) => onQueryChange(event.target.value)}
        />
      </label>
    </div>
  );
}
