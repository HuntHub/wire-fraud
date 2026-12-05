type SkeletonBlockProps = {
  className?: string;
};

/** Presentational pulse block. Hide from AT; wrap regions with aria-busy instead. */
export function SkeletonBlock({ className = "" }: SkeletonBlockProps) {
  return <div aria-hidden="true" className={`animate-pulse rounded-sm bg-line/70 ${className}`} />;
}

export function DeskSliceFallback() {
  return (
    <div className="space-y-4" aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading desk slice</span>
      <SkeletonBlock className="h-4 w-40" />
      <SkeletonBlock className="h-24 w-full" />
      <SkeletonBlock className="h-24 w-full" />
      <SkeletonBlock className="h-16 w-3/4" />
    </div>
  );
}

export function QueueTriageSkeleton() {
  return (
    <div className="space-y-4" aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading queue</span>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {Array.from({ length: 4 }, (_, index) => (
          <div key={index} className="rounded-sm bg-card px-4 py-3 ring-1 ring-line">
            <SkeletonBlock className="h-3 w-24" />
            <SkeletonBlock className="mt-3 h-7 w-20" />
          </div>
        ))}
      </div>
      <SkeletonBlock className="h-10 w-full" />
      <div className="space-y-3">
        {Array.from({ length: 3 }, (_, index) => (
          <div key={index} className="rounded-sm bg-card px-4 py-4 ring-1 ring-line">
            <SkeletonBlock className="h-5 w-1/2" />
            <SkeletonBlock className="mt-3 h-4 w-3/4" />
            <SkeletonBlock className="mt-3 h-8 w-40" />
          </div>
        ))}
      </div>
    </div>
  );
}

export function DossierSkeleton() {
  return (
    <div className="space-y-4" aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading dossier</span>
      <div className="rounded-sm bg-card p-5 ring-1 ring-line">
        <SkeletonBlock className="h-4 w-48" />
        <SkeletonBlock className="mt-4 h-6 w-2/3" />
        <SkeletonBlock className="mt-3 h-4 w-1/2" />
        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          <SkeletonBlock className="h-16 w-full" />
          <SkeletonBlock className="h-16 w-full" />
        </div>
      </div>
      <div className="rounded-sm bg-card p-5 ring-1 ring-line">
        <SkeletonBlock className="h-4 w-40" />
        <SkeletonBlock className="mt-4 h-4 w-full" />
        <SkeletonBlock className="mt-2 h-4 w-5/6" />
        <SkeletonBlock className="mt-2 h-4 w-2/3" />
      </div>
    </div>
  );
}

export function VendorsListSkeleton() {
  return (
    <div aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading vendors</span>
      <ul className="divide-y divide-line rounded-sm bg-card ring-1 ring-line">
        {Array.from({ length: 4 }, (_, index) => (
          <li key={index} className="grid gap-2 px-4 py-3 sm:grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)_auto]">
            <div>
              <SkeletonBlock className="h-4 w-40" />
              <SkeletonBlock className="mt-2 h-3 w-24" />
            </div>
            <div>
              <SkeletonBlock className="h-4 w-32" />
              <SkeletonBlock className="mt-2 h-3 w-28" />
            </div>
            <SkeletonBlock className="h-3 w-20" />
          </li>
        ))}
      </ul>
    </div>
  );
}

export function SubmitVendorsSkeleton() {
  return (
    <div className="mt-4 space-y-4" aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading beneficiaries</span>
      <div>
        <SkeletonBlock className="h-4 w-24" />
        <SkeletonBlock className="mt-1 h-10 w-full" />
      </div>
      <div>
        <SkeletonBlock className="h-4 w-28" />
        <SkeletonBlock className="mt-1 h-10 w-full" />
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <div>
          <SkeletonBlock className="h-4 w-16" />
          <SkeletonBlock className="mt-1 h-10 w-full" />
        </div>
        <div>
          <SkeletonBlock className="h-4 w-20" />
          <SkeletonBlock className="mt-1 h-10 w-full" />
        </div>
        <div>
          <SkeletonBlock className="h-4 w-28" />
          <SkeletonBlock className="mt-1 h-10 w-full" />
        </div>
        <div>
          <SkeletonBlock className="h-4 w-28" />
          <SkeletonBlock className="mt-1 h-10 w-full" />
        </div>
      </div>
      <SkeletonBlock className="h-4 w-64" />
      <div className="flex flex-wrap gap-2">
        <SkeletonBlock className="h-9 w-[7.5rem]" />
        <SkeletonBlock className="h-9 w-40" />
      </div>
    </div>
  );
}

export function SubmitGuideSkeleton() {
  return (
    <aside className="rounded-sm bg-card p-5 ring-1 ring-line" aria-busy="true" aria-live="polite">
      <span className="sr-only">Loading risk preview</span>
      <SkeletonBlock className="h-5 w-40" />
      <SkeletonBlock className="mt-3 h-16 w-full" />
      <SkeletonBlock className="mt-4 h-24 w-full" />
    </aside>
  );
}
