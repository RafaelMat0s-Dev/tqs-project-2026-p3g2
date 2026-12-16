const rotas = require("./lighthouse/rotas.json");

module.exports = {
  ci: {
    collect: {
      startServerCommand: "node lighthouse/iniciar.ts",
      startServerReadyPattern: "Lighthouse: servidor em",
      url: rotas.map((rota) => `http://127.0.0.1:4180${rota.url}`),
      numberOfRuns: 1,
      settings: {
        chromeFlags: "--no-sandbox --headless=new",
        onlyCategories: ["accessibility", "best-practices"],
      },
    },
    assert: {
      assertions: {
        "categories:accessibility": ["error", { minScore: 0.9 }],
        // A nota de 0,9 deixa passar uma falha de contraste numa página; o contraste bloqueia sempre.
        "color-contrast": "error",
        "categories:best-practices": ["warn", { minScore: 0.9 }],
      },
    },
    upload: {
      target: "filesystem",
      outputDir: ".lighthouseci",
    },
  },
};
