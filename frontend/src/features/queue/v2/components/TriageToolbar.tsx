export type TriageLane = "ACTIONABLE" | "CALLBACK" | "OPEN" | "RESOLVED" | "ALL";
export type TriageSort = "RISK_DESC" | "AMOUNT_DESC" | "NEWEST";

const LANES: ReadonlyArray<{ id: TriageLane; label: string }> = [
  { id: "ACTIONABLE", label: "Needs My Signature" },
  { id: "CALLBACK", label: "Callback Holds" },
  { id: "OPEN", label: "All Open" },
  { id: "RESOLVED", label: "Closed / Released" },
  { id: "ALL", label: "Everything" },
];

type TriageToolbarProps = {
  lane: TriageLane;
  sortBy: TriageSort;
  query: string;
  onLaneChange: (lane: TriageLane) => void;
  onSortChange: (sort: TriageSort) => void;
  onQueryChange: (query: string) => void;
};

export function TriageToolbar({
  lane,
  sortBy,
  query,
  onLaneChange,
  onSortChange,
  onQueryChange,
}: TriageToolbarProps) {
  return (
    <div className="mt-4 flex flex-col gap-3 rounded-sm bg-card p-3 ring-1 ring-line lg:flex-row lg:items-end lg:justify-between">
      <div>
        <span className="block font-mono text-[11px] uppercase tracking-wider text-[#4C6578]">
          Triage Lane
        </span>
        <div className="mt-1.5 flex flex-wrap gap-1.5" role="tablist" aria-label="Triage lanes">
          {LANES.map((item) => {
            const active = lane === item.id;
            return (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => onLaneChange(item.id)}
                className={`rounded-sm px-2.5 py-1.5 text-xs font-semibold ring-1 ${
                  active ? "bg-deep text-white ring-deep" : "bg-paper text-ink ring-line"
                }`}
              >
                {item.label}
              </button>
            );
          })}
        </div>
      </div>

      <div className="flex min-w-0 flex-col gap-2 sm:flex-row sm:items-end">
        <label className="block w-full min-w-0 text-xs font-semibold text-[#314556] sm:w-auto" htmlFor="triage-sort">
          Sort
          <select
            id="triage-sort"
            value={sortBy}
            onChange={(event) => onSortChange(event.target.value as TriageSort)}
            className="mt-1 block w-full min-w-0 rounded-sm border border-line bg-white px-2.5 py-1.5 text-base font-normal text-ink sm:min-w-[12rem]"
          >
            <option value="RISK_DESC">Highest risk first</option>
            <option value="AMOUNT_DESC">Largest amount first</option>
            <option value="NEWEST">Newest first</option>
          </select>
        </label>
        <label className="block w-full min-w-0 text-xs font-semibold text-[#314556] sm:w-auto" htmlFor="triage-search">
          Filter
          <input
            id="triage-search"
            value={query}
            onChange={(event) => onQueryChange(event.target.value)}
            placeholder="Vendor, flag, or wire id"
            className="mt-1 block w-full min-w-0 rounded-sm border border-line bg-white px-2.5 py-1.5 text-base font-normal text-ink sm:min-w-[14rem]"
          />
        </label>
      </div>
    </div>
  );
}
