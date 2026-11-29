/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        paper: "#E6EEF3",
        ink: "#101C2C",
        fed: "#1C4E7D",
        deep: "#16395A",
        card: "#F4F8FA",
        line: "#C8D5DF",
        stamp: "#8E2F2A",
        release: "#1F6B45",
        hold: "#8A5A10",
      },
      fontFamily: {
        sans: ["Schibsted Grotesk", "sans-serif"],
        mono: ["IBM Plex Mono", "ui-monospace", "monospace"],
      },
      boxShadow: {
        slip: "0 18px 40px rgba(16, 28, 44, 0.08)",
      },
    },
  },
  plugins: [],
};
