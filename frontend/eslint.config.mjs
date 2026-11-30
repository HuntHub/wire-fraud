import js from "@eslint/js";
import tseslint from "typescript-eslint";
import reactHooks from "eslint-plugin-react-hooks";
import eslintComments from "@eslint-community/eslint-plugin-eslint-comments";

export default [
  {
    ignores: ["dist/**", "node_modules/**"],
  },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    files: ["src/**/*.{ts,tsx}"],
    plugins: {
      "react-hooks": reactHooks,
      "@eslint-community/eslint-comments": eslintComments,
    },
    rules: {
      "react-hooks/rules-of-hooks": "error",
      "react-hooks/exhaustive-deps": "error",
      "@eslint-community/eslint-comments/no-use": ["error", { allow: [] }],
      "@typescript-eslint/ban-ts-comment": "error",
      "no-warning-comments": [
        "error",
        { terms: ["todo", "fixme", "hack", "xxx"], location: "start" },
      ],
    },
  },
  {
    files: ["src/features/**/*.{ts,tsx}", "src/shared/**/*.{ts,tsx}"],
    rules: {
      "no-restricted-globals": [
        "error",
        {
          name: "fetch",
          message:
            "Raw fetch is banned in src/features/ and src/shared/. Route HTTP through src/platform/api/httpClient.ts from the slice api.ts.",
        },
      ],
      "no-restricted-syntax": [
        "error",
        {
          selector: "CallExpression[callee.name='useEffect']",
          message:
            "useEffect is banned in src/features/ and src/shared/. Use TanStack Query (useQuery/useMutation) or compute derived values during render.",
        },
        {
          selector: "CallExpression[callee.name='setTimeout']",
          message:
            "Raw setTimeout is banned in src/features/ and src/shared/. Use declarative state transitions or TanStack Query.",
        },
        {
          selector: "CallExpression[callee.name='setInterval']",
          message:
            "Raw setInterval is banned in src/features/ and src/shared/. Use TanStack Query refetchInterval.",
        },
        {
          selector: "CallExpression[callee.name='requestAnimationFrame']",
          message:
            "requestAnimationFrame is banned in src/features/ and src/shared/.",
        },
        {
          selector: "CallExpression[callee.name='useFeatureFlag']",
          message:
            "Inline feature flags are banned inside src/features/ and src/shared/. Gate versions exclusively in src/platform/shell/FeatureSlot.tsx.",
        },
        {
          selector: "CallExpression[callee.object.name='window'][callee.property.name='fetch']",
          message:
            "window.fetch is banned in src/features/ and src/shared/. Use src/platform/api/httpClient.ts from the slice api.ts.",
        },
      ],
    },
  },
];
