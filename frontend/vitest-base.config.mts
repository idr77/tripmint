import { defineConfig } from 'vitest/config';

// Configuration Vitest de base chargée par `@angular/build:unit-test` (`runnerConfig`).
// Elle centralise le dossier de sortie de la couverture afin que SonarQube / SonarCloud
// lise `frontend/coverage/lcov.info` depuis la racine du monorepo.
// Les chemins `SF:` du rapport LCOV sont préfixés `frontend/` via l'option
// `coverageReporters` (`projectRoot: ".."`) déclarée dans `angular.json`.
export default defineConfig({
  test: {
    coverage: {
      reportsDirectory: 'coverage',
    },
  },
});
