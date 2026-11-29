/** @type {import('dependency-cruiser').IConfiguration} */
module.exports = {
  forbidden: [
    {
      name: "no-circular",
      severity: "error",
      comment: "Circular imports are forbidden across the frontend desk.",
      from: {},
      to: { circular: true },
    },
    {
      name: "all-modules-inside-three-tiers",
      severity: "error",
      comment: "All TypeScript modules in src/ (besides main.tsx and vite-env.d.ts) must reside in platform/, shared/, or features/<name>/v<N>/.",
      from: {
        path: "^src/",
        pathNot: "^src/(main\\.tsx$|vite-env\\.d\\.ts$|platform/|shared/|features/[^/]+/v[0-9]+/)",
      },
      to: {},
    },
    {
      name: "no-cross-feature-imports",
      severity: "error",
      comment: "Features (submit, queue, dossier) must be 100% isolated. Promote dumb primitives to src/shared/ui instead.",
      from: { path: "^src/features/([^/]+)/" },
      to: { path: "^src/features/([^/]+)/", pathNot: "^src/features/$1/" },
    },
    {
      name: "no-cross-version-imports",
      severity: "error",
      comment: "Feature versions (v1/v2) cannot import from each other.",
      from: { path: "^src/features/([^/]+)/(v[0-9]+)/" },
      to: { path: "^src/features/([^/]+)/(v[0-9]+)/", pathNot: "^src/features/$1/$2/" },
    },
    {
      name: "shared-must-stay-pure",
      severity: "error",
      comment: "src/shared/ cannot import from platform/ or features/.",
      from: { path: "^src/shared/" },
      to: { path: "^src/(platform|features)/" },
    },
    {
      name: "platform-cannot-import-features-except-slot",
      severity: "error",
      comment: "Only FeatureSlot.tsx may lazy-load feature slices.",
      from: { path: "^src/platform/", pathNot: "^src/platform/shell/FeatureSlot\\.tsx$" },
      to: { path: "^src/features/" },
    },
    {
      name: "features-never-use-raw-fetch",
      severity: "error",
      comment: "Feature slices must route HTTP calls through src/platform/api/httpClient.ts.",
      from: { path: "^src/features/([^/]+)/(v[0-9]+)/(?!api\\.ts$)" },
      to: { path: "^src/platform/api/httpClient\\.ts$" },
    },
  ],
  options: {
    doNotFollow: { path: "node_modules" },
    tsConfig: { fileName: "tsconfig.json" },
  },
};
