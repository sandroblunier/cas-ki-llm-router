# Stack-Entscheid Chatbot (Realisierungsschritt 1)

Stand: 22.12.2026. Schliesst offenen Punkt 12 für den Bereich Frontend und ergänzt `../../router/docs/stack-entscheid.md`. Gilt ab Schritt 2 verbindlich.

| Bereich    | Entscheid                                                                  | Begründung                                                                                                                                       |
| ---------- | -------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| Frontend   | Angular 22, Angular Material                                               | Standard gemäss Design. Bestätigungsdialog (Schritt 3) sowie Live-Fortschritt und Konfusionsmatrizen (Schritt 4) lassen sich darin gut umsetzen. |
| Proxy      | nginx (`nginx-unprivileged`)                                               | Liefert die Oberfläche aus und setzt den API-Schlüssel serverseitig, ohne eigenes Backend.                                                       |
| Markdown   | `marked` und der Sanitizer von Angular                                     | Kleine Abhängigkeit; Bilder und HTML sind im Renderer gesperrt.                                                                                  |
| Tests      | Vitest, Playwright                                                         | Vitest ist der Standard von Angular 22; Playwright prüft im echten Browser gegen einen simulierten Router.                                       |
| Deployment | Docker-Image für ARM64 und AMD64, gemeinsames Compose in `implementation/` | Ein Befehl startet Router und Chatbot.                                                                                                           |

**Verworfen: Streamlit.** Schneller gebaut, und der Schlüssel bliebe ebenfalls auf dem Server. Bei Dialogen, Live-Fortschritt und eigenem Layout stösst es früher an Grenzen. Der Entscheid beruht auf diesem Vergleich, ein Streamlit-Prototyp wurde nicht gebaut.
