/**
 * Matrix lock for platform/rbac/deskCapabilities.ts — keep in sync when roles change.
 * Run: node scripts/assert-desk-capabilities.mjs
 */
import { spawnSync } from "node:child_process";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const entry = path.join(root, "frontend/src/platform/rbac/deskCapabilities.ts");

const probe = `
import {
  canAccessFeature,
  defaultFeatureForRole,
  capabilitiesForRole,
} from ${JSON.stringify(pathToFileURL(entry).href)};

const roles = ["SUBMITTER", "CALLBACK_OFFICER", "FINANCE_MANAGER", "CONTROLLER", "VP_FINANCE"];
const expected = {
  SUBMITTER: ["submit", "queue", "dossier"],
  CALLBACK_OFFICER: ["queue", "dossier"],
  FINANCE_MANAGER: ["queue", "dossier", "vendors"],
  CONTROLLER: ["queue", "dossier", "vendors"],
  VP_FINANCE: ["queue", "dossier"],
};
const features = ["submit", "queue", "dossier", "vendors"];

for (const role of roles) {
  const caps = [...capabilitiesForRole(role)].sort();
  assert.deepEqual(caps, [...expected[role]].sort(), role + " capabilities");
  for (const feature of features) {
    assert.equal(
      canAccessFeature(role, feature),
      expected[role].includes(feature),
      role + " -> " + feature,
    );
  }
  assert.equal(
    defaultFeatureForRole(role),
    role === "SUBMITTER" ? "submit" : "queue",
    role + " default home",
  );
}
assert.equal(canAccessFeature("SUBMITTER", "unknown-slot"), false);
console.log("DESK_CAPABILITIES_OK");
`;

const result = spawnSync(
  process.execPath,
  ["--experimental-strip-types", "--input-type=module", "-e", probe],
  { cwd: root, encoding: "utf8" },
);

if (result.status !== 0) {
  process.stderr.write(result.stderr || result.stdout || "capability assert failed\n");
  process.exit(result.status ?? 1);
}
process.stdout.write(result.stdout);
