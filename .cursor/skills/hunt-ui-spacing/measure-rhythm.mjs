#!/usr/bin/env node
/**
 * Pass B helper: sibling gap rhythm on Wire Desk surfaces.
 * Usage: WEB_URL=http://127.0.0.1:15203 node .cursor/skills/hunt-ui-spacing/measure-rhythm.mjs
 */
import { createRequire } from "module";
import { mkdirSync, writeFileSync } from "fs";
import { join } from "path";

const require = createRequire(join(process.cwd(), "frontend/package.json"));
const { chromium } = require("playwright");

const WEB_URL = process.env.WEB_URL ?? `http://127.0.0.1:${process.env.WEB_PORT ?? "15173"}`;
const WIDTH = Number(process.env.VIEWPORT_WIDTH ?? 390);
const outDir = join(process.cwd(), ".artifacts", `ui-spacing-${Date.now()}`);
mkdirSync(outDir, { recursive: true });

async function measureSubmit(page) {
  return page.evaluate(() => {
    const form = document.querySelector("form");
    if (!form) return { error: "no form" };
    const select = form.querySelector("select");
    const legal = form.querySelector("#legal-name")?.closest("label");
    const legalGroup = legal?.parentElement?.classList.contains("mt-4") ? legal.parentElement : legal;
    const grid = form.querySelector(".grid");
    const g = (a, b) => (a && b ? +(b.getBoundingClientRect().top - a.getBoundingClientRect().bottom).toFixed(1) : null);
    return {
      surface: "submit-form",
      selectToLegal: g(select, legalGroup),
      legalToGrid: g(legalGroup, grid),
      flagsH: +((document.querySelector("aside .flex.flex-wrap")?.getBoundingClientRect().height) ?? 0).toFixed(1),
    };
  });
}

async function measureVendors(page) {
  await page.getByRole("button", { name: "Vendors", exact: true }).click();
  await page.getByRole("radio", { name: /Carol|FINANCE_MANAGER/i }).first().click();
  await page.waitForTimeout(400);
  return page.evaluate(() => {
    const form = document.querySelector("form");
    if (!form) return { surface: "vendors-form", error: "no form (wrong persona?)" };
    const kids = [...form.children].filter((el) => el.tagName !== "SCRIPT");
    const gaps = [];
    for (let i = 0; i < kids.length - 1; i++) {
      const a = kids[i].getBoundingClientRect();
      const b = kids[i + 1].getBoundingClientRect();
      gaps.push({
        from: (kids[i].textContent || "").replace(/\s+/g, " ").trim().slice(0, 28),
        to: (kids[i + 1].textContent || "").replace(/\s+/g, " ").trim().slice(0, 28),
        gap: +(b.top - a.bottom).toFixed(1),
      });
    }
    return { surface: "vendors-form", gaps };
  });
}

function flagRhythm(report) {
  const issues = [];
  if (report.submit?.selectToLegal != null && report.submit.selectToLegal < 8) {
    issues.push(`submit: select→legal gap ${report.submit.selectToLegal}px (expected ~16)`);
  }
  if (report.submit?.legalToGrid != null && report.submit.legalToGrid < 8) {
    issues.push(`submit: legal→grid gap ${report.submit.legalToGrid}px (expected ~16)`);
  }
  if (report.submit?.selectToLegal != null && report.submit?.legalToGrid != null) {
    const d = Math.abs(report.submit.selectToLegal - report.submit.legalToGrid);
    if (d > 4) {
      issues.push(`submit: rhythm mismatch |select→legal − legal→grid| = ${d}px`);
    }
  }
  for (const row of report.vendors?.gaps ?? []) {
    if (row.gap < 4 && !/button|error/i.test(row.from)) {
      issues.push(`vendors: tight gap ${row.gap}px between "${row.from}" → "${row.to}"`);
    }
  }
  return issues;
}

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage({ viewport: { width: WIDTH, height: 900 } });
await page.goto(WEB_URL, { waitUntil: "networkidle" });
await page.getByRole("radio", { name: /Alice|SUBMITTER/i }).first().click();

const report = {
  webUrl: WEB_URL,
  viewport: WIDTH,
  submit: await measureSubmit(page),
  vendors: await measureVendors(page),
};
report.issues = flagRhythm(report);

writeFileSync(join(outDir, "rhythm.json"), JSON.stringify(report, null, 2));
await page.screenshot({ path: join(outDir, "rhythm.png"), fullPage: true });
await browser.close();

console.log(JSON.stringify(report, null, 2));
console.log(`\nWrote ${outDir}`);
if (report.issues.length) {
  console.error("\nRHYTHM ISSUES:");
  for (const issue of report.issues) console.error(`- ${issue}`);
  process.exitCode = 1;
}
