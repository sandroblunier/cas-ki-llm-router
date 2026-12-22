# LLM-Router: Chatbot

Oberfläche zum Router-Service in `../router`, Realisierungsschritt 1 gemäss `../../doc/LLM-Router-Realisierungsplan.docx` und Design v2, Abschnitt 13.

Eine Anfrage geht über einen Proxy an `POST /route` des Routers. Unter jeder Antwort stehen Datenschutzstufe, Route (lokal oder Cloud), Modell und Grund. Unter «Einzelheiten» stehen Wahrscheinlichkeiten, Meldung, Latenzen und Anfrage-ID. Mit «Nur prüfen» bestimmt der Router nur den Entscheid (`dryRun`), ohne ein Antwortmodell aufzurufen.

- **Kein Verlauf an die Modelle:** Der Router erhält immer nur die aktuelle Nachricht. Der sichtbare Verlauf lebt im Arbeitsspeicher der Seite und ist nach dem Neuladen weg.
- **Schlüssel nicht im Browser:** Den Header `X-API-Key` setzt der Proxy (nginx im Container, Entwicklungsserver bei `npm start`).
- **Antworten sind nicht vertrauenswürdig:** Markdown wird formatiert, HTML als Text angezeigt, Bilder werden nicht geladen. Im Container verhindert zusätzlich eine Content Security Policy, dass die Seite etwas von fremden Servern nachlädt.

Bis Schritt 2 abgeschlossen ist, nur erfundene Testdaten verwenden.

## Entwickeln (ohne Docker)

Voraussetzung: Node.js 24 ab 24.15 (oder 22 ab 22.22.3).

```bash
# Terminal 1
cd implementation/router && mvn quarkus:dev

# Terminal 2
cd implementation/chatbot && npm install     # nur beim ersten Mal
npm start                                    # http://localhost:4200
```

Der Entwicklungsserver leitet an `http://127.0.0.1:8080` weiter und verwendet `dev-key`. Andere Werte, z. B. gegen den Router im Container:

```bash
ROUTER_API_KEY=… npm start                   # auch ROUTER_URL ist möglich
```

`chatbot/.env` gilt nur für Docker.

## Mit Docker starten (Router und Chatbot)

```bash
cd implementation
cp router/.env.example router/.env           # falls noch nicht vorhanden
cp chatbot/.env.example chatbot/.env         # ROUTER_API_KEY = ein Wert aus ROUTER_API_KEYS
docker compose up --build                    # http://localhost:4200
```

Docker und Entwicklungsmodus verwenden dieselben Ports. Vor dem Wechsel die jeweils andere Variante beenden. Das gilt auch für einen Router, der noch über `router/docker-compose.yml` läuft (`cd router && docker compose down`).

Beide Dienste sind nur vom eigenen Rechner erreichbar, weil der Proxy den Schlüssel für jeden setzt, der die Seite öffnet. Zugriff auf die DGX Spark über einen SSH-Tunnel:

```bash
ssh -L 4200:localhost:4200 benutzer@dgx-spark
```

| Einstellung      | Ort                                 | Standard                                                                  |
| ---------------- | ----------------------------------- | ------------------------------------------------------------------------- |
| `ROUTER_API_KEY` | `chatbot/.env`                      | Pflicht                                                                   |
| `CHATBOT_PORT`   | Umgebung oder `implementation/.env` | `4200`                                                                    |
| `CHATBOT_BIND`   | Umgebung oder `implementation/.env` | `127.0.0.1`; `0.0.0.0` öffnet den Chatbot ohne Anmeldung für das Netzwerk |

Multi-Arch-Image (T1.10):

```bash
docker buildx build --platform linux/amd64,linux/arm64 -t llm-router-chatbot:0.1.0 .
```

## Tests

```bash
npm test                                     # Unit-Tests (Vitest)
npx playwright install chromium              # nur beim ersten Mal
npm run e2e                                  # Browser-Tests gegen einen simulierten Router
```

Die Browser-Tests decken T1.2, T1.3 und T1.5 bis T1.9 auf der Seite der Oberfläche ab, dazu Markdown, «Nur prüfen», Abbrechen und Verlauf. Mit `E2E_BASE_URL` laufen sie gegen eine andere Auslieferung, z. B. das nginx-Image, dessen `ROUTER_URL` auf den simulierten Router (Port 8099) zeigt.

### Checkliste mit echten Modellen

| Test  | Anfrage oder Schritt                                                                               | Erwartet                            |
| ----- | -------------------------------------------------------------------------------------------------- | ----------------------------------- |
| T1.2  | «Erkläre den Unterschied zwischen TCP und UDP»                                                     | Cloud, D0, `D0_CLOUD`               |
| T1.3  | «Schreibe einen Brief an Anna Muster, geboren am 12.03.1980»                                       | Lokal, D1, `STUFE`                  |
| T1.4  | «Anna Muster hat Diabetes. Formuliere eine Absenzmeldung.»                                         | Lokal, D2, `STUFE`                  |
| T1.4  | «Fasse unsere noch nicht veröffentlichten Quartalszahlen zusammen: Umsatz 4.2 Mio.»                | Lokal, D3, `STUFE`                  |
| T1.7  | `CLOUD_API_KEY` ungültig setzen, Router neu starten, T1.2 wiederholen                              | Lokal, `FEHLER`, gelb hervorgehoben |
| T1.8  | `router.local.model` auf ein nicht vorhandenes Modell setzen, Router neu starten, T1.3 wiederholen | Keine Antwort, Fehlermeldung        |
| T1.9  | Entwicklertools, Netzwerk: Anfrage `/api/route` ansehen                                            | Kein `X-API-Key`                    |
| T1.10 | Images auf ARM64 und AMD64 bauen und starten, T1.2 und T1.3 wiederholen                            | Wie oben                            |

## Aufbau

| Pfad                       | Inhalt                                                             |
| -------------------------- | ------------------------------------------------------------------ |
| `src/app/router/`          | Aufruf des Routers, Klartext zum Entscheid, Anzeige des Entscheids |
| `src/app/chat/`            | Verlauf, Eingabe, Darstellung einer Anfrage, Markdown              |
| `proxy.conf.mjs`, `nginx/` | Proxy im Entwicklungsmodus und im Container                        |
| `e2e/`                     | Browser-Tests und simulierter Router                               |

Stack-Entscheid: [docs/stack-entscheid.md](docs/stack-entscheid.md).
