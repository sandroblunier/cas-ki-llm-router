# LLM-Router: Router-Service

Realisierungsschritt 1 (Durchstich ohne Chatbot) gemäss `../../doc/LLM-Router-Realisierungsplan.docx` und Design v2.

Der Router nimmt eine Anfrage entgegen, lässt das Entscheidungsmodell kev nur die Datenschutzstufe D0–D3 bestimmen und leitet weiter. kev ist ein System-One-Modell: Es wird über `POST /v1/systemone` mit einer choice-Frage (Optionen D0–D3) aufgerufen und liefert die Wahrscheinlichkeit je Stufe. Die Antwortmodelle laufen über `POST /api/chat` (Ollama); das Cloud-Modell wahlweise über die Claude API (`router.cloud.provider=anthropic`, offizielles Anthropic-Java-SDK).

| Ergebnis von Entscheid 1 | Ziel | Grund |
|---|---|---|
| Fehler, Timeout, ungültige Ausgabe | lokal (`LOCAL_COMPLEX`) | `FEHLER` |
| D1, D2, D3 | lokal | `STUFE` |
| D0 mit P(D0) < 0.95 | lokal | `ZWEIFEL` |
| D0 mit P(D0) ≥ 0.95 | `CLOUD` | `D0_CLOUD` |

Fällt die Cloud aus, antwortet das lokale Modell (Grund `FEHLER`). Fällt das lokale Modell aus, antwortet der Router mit HTTP 503 und Status `ERROR`, ohne Weiterleitung in die Cloud.

Noch nicht enthalten: Normalisierung, Veto, Anhänge, Datenbank (Schritt 2); Komplexität, Bestätigung (Schritt 3); Evaluation (Schritt 4).

## Voraussetzungen

- Java 25 und Maven 3.9 (oder nur Docker)
- Ollama mit System-One-Unterstützung (im Prototyp 0.40.6), `kev` und `gemma3:4b` (`ollama pull gemma3:4b`)
- API-Key für die Claude API (Cloud-Modell Claude Sonnet 5) als `CLOUD_API_KEY` in `.env`

## Lokal starten (Dev-Modus)

```bash
mvn quarkus:dev                  # X-API-Key im Dev-Modus: dev-key
```

```bash
curl -s localhost:8080/route -H 'X-API-Key: dev-key' -H 'Content-Type: application/json' \
  -d '{"prompt":"Erkläre den Unterschied zwischen TCP und UDP"}' | jq
```

Antwort (gekürzt):

```json
{
  "id": "…",
  "status": "ANSWERED",
  "privacyLevel": "D0",
  "target": "CLOUD",
  "model": "gemma4:31b-cloud",
  "reasons": { "reason": "D0_CLOUD", "cloudProbability": 0.98, "privacyConfidence": 0.89, "piiTypes": [],
               "privacyProbabilities": { "D0": 0.98, "D1": 0.01, "D2": 0.005, "D3": 0.005 } },
  "answer": "…",
  "timings": { "decisionMs": 840, "answerMs": 3100, "totalMs": 3950 }
}
```

**Swagger UI**: http://localhost:8080/q/swagger-ui (im Dev-Modus immer, im Docker-Image nur mit `SWAGGER_UI=true`, siehe Docker). Oben rechts «Authorize» wählen, `dev-key` (Dev-Modus) bzw. den Wert von `ROUTER_API_KEYS` (Container) eintragen, dann `POST /route` mit «Try it out» ausführen. Die OpenAPI-Beschreibung liegt unter `/q/openapi`.

`"dryRun": true` führt nur Entscheid 1 aus. `/q/health` ist ohne Schlüssel erreichbar, alle anderen Endpunkte verlangen `X-API-Key` (sonst 401).

## Konfiguration

Die Standardwerte stehen im JAR (`src/main/resources/application.properties`). Eigene Werte setzt du an zwei Orten, beide liest Quarkus beim Start aus dem Arbeitsverzeichnis `router/`:

| Datei | Inhalt | Vorrang |
|---|---|---|
| `config/application.properties` | Modelle, Adressen, Timeouts, Schwelle (`router.local.model=gemma3:4b`) | überschreibt die Standardwerte |
| `.env` (Vorlage `.env.example`, nicht eingecheckt) | Schlüssel: `ROUTER_API_KEYS`, `CLOUD_API_KEY` | überschreibt beides |

Umgebungsvariablen wirken wie `.env` (`router.local.model` → `ROUTER_LOCAL_MODEL`). Docker Compose mountet `config/` in den Container und liest `.env` ebenfalls.

| Schlüssel | Standard |
|---|---|
| `router.decision.base-url` / `.model` / `.timeout` | `http://localhost:11434` / `kev` / `15s` |
| `router.local.base-url` / `.model` / `.timeout` | `http://localhost:11434` / `gemma3:4b` / `120s` |
| `router.cloud.provider` | `ollama` oder `anthropic` (Standard im JAR: `ollama`; in `config/`: `anthropic`) |
| `router.cloud.base-url` / `.model` / `.timeout` | JAR: `http://localhost:11434` / `gemma4:31b-cloud` / `120s`; `config/`: `https://api.anthropic.com` / `claude-sonnet-5` |
| `router.cloud.api-key` | `$CLOUD_API_KEY` aus `.env` (Claude API oder Ollama Cloud) |
| `router.cloud.max-tokens` | `16000` (nur Anthropic) |
| `router.privacy.threshold` | `0.95` |
| `router.security.api-keys` | `$ROUTER_API_KEYS` (Pflicht ausserhalb Dev/Test) |

Das Cloud-Modell ist in `config/application.properties` auf Claude Sonnet 5 über die Claude API eingestellt; der Schlüssel steht als `CLOUD_API_KEY` in `.env` (API-Key aus der Claude Console). Schlägt der Aufruf fehl oder lehnt Claude ab (`stop_reason: refusal`), antwortet das lokale Modell (Grund `FEHLER`). Alternative ohne Schlüssel: `router.cloud.provider=ollama` mit `gemma4:31b-cloud` über den lokalen, bei ollama.com angemeldeten Ollama-Daemon.

Die Frage von Entscheid 1 (Anweisung und Beschreibung der Stufen D0–D3) steht in `src/main/resources/prompts/privacy-decision.question.json`. Die Schwelle gilt für P(D0), nicht für die `confidence` von System One (Entropiemass, nicht kalibriert); diese wird nur als `privacyConfidence` ausgegeben. PII-Arten liefert die choice-Frage nicht, `piiTypes` bleibt vorerst leer.

## Tests

```bash
mvn verify
```

49 Tests: Routing-Policy, Validierung der kev-Ausgabe und die Testfälle T1.2 bis T1.8 mit WireMock (Cloud nie bei D1–D3 oder Fehlern, Cloud-Ausfall → lokal, lokaler Ausfall → 503), dazu Dry Run und X-API-Key.

## Testset gegen echte Modelle (T1.2–T1.5, Latenz)

84 synthetische Anfragen (je 7 pro Stufe in DE, FR, EN) in `testset/testset-schritt1.csv`.

```bash
ROUTER_API_KEY=dev-key python3 scripts/run_testset.py            # nur Entscheid 1 (Dry Run)
ROUTER_API_KEY=dev-key python3 scripts/run_testset.py --answer   # mit Antwortmodellen
```

Ausgabe: Genauigkeit, Konfusionsmatrix, Cloud-Leaks, Latenz von Entscheid 1 (Median, p95); Details als CSV in `results/`. Exit-Code 1, wenn eine D1–D3-Anfrage in die Cloud ginge.

## Docker

```bash
cp .env.example .env               # ROUTER_API_KEYS setzen
docker compose up --build
```

Die Swagger UI ist im Compose-Build standardmässig enthalten (`SWAGGER_UI=true`) und läuft dann unter http://localhost:8080/q/swagger-ui. Für die DGX Spark `SWAGGER_UI=false` in `.env` setzen und neu bauen (`docker compose up --build`); der Schalter wirkt nur beim Bauen.

Multi-Arch-Image (T1.10):

```bash
docker buildx build --platform linux/amd64,linux/arm64 --build-arg SWAGGER_UI=false -t llm-router:0.1.0 .
```

Im Container zeigen alle drei Modelladressen standardmässig auf `http://host.docker.internal:11434` (Ollama auf dem Host). Auf der DGX Spark `OLLAMA_URL` in `.env` auf das dortige Ollama setzen.

## Stack-Entscheid

Siehe [docs/stack-entscheid.md](docs/stack-entscheid.md).
