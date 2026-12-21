# LLM-Router: Router-Service

Realisierungsschritt 1 (Durchstich ohne Chatbot) gemäss `doc/LLM-Router-Realisierungsplan.docx` und Design v2.

Der Router nimmt eine Anfrage entgegen, lässt das Entscheidungsmodell (kev) nur die Datenschutzstufe D0–D3 bestimmen und leitet weiter:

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
- Ollama mit `kev` und `gemma3:4b` (`ollama pull gemma3:4b`)
- API-Key für Ollama Cloud (https://ollama.com/settings/keys) für `gemma4:31b`

## Lokal starten (Dev-Modus)

```bash
export OLLAMA_API_KEY=...        # für das Cloud-Modell
mvn quarkus:dev                  # API-Key im Dev-Modus: dev-key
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
  "model": "gemma4:31b",
  "reasons": { "reason": "D0_CLOUD", "cloudProbability": 0.98, "piiTypes": [],
               "privacyProbabilities": { "D0": 0.98, "D1": 0.01, "D2": 0.005, "D3": 0.005 } },
  "answer": "…",
  "timings": { "decisionMs": 840, "answerMs": 3100, "totalMs": 3950 }
}
```

`"dryRun": true` führt nur Entscheid 1 aus. `/q/health` ist ohne Schlüssel erreichbar, alle anderen Endpunkte verlangen `X-API-Key` (sonst 401).

## Konfiguration

Alle Werte stehen in `src/main/resources/application.properties` und lassen sich per Umgebungsvariable überschreiben (`router.local.model` → `ROUTER_LOCAL_MODEL`).

| Schlüssel | Standard |
|---|---|
| `router.decision.base-url` / `.model` / `.timeout` | `http://localhost:11434` / `kev` / `15s` |
| `router.local.base-url` / `.model` / `.timeout` | `http://localhost:11434` / `gemma3:4b` / `120s` |
| `router.cloud.base-url` / `.model` / `.timeout` / `.api-key` | `https://ollama.com` / `gemma4:31b` / `120s` / `$OLLAMA_API_KEY` |
| `router.privacy.threshold` | `0.95` |
| `router.security.api-keys` | `$ROUTER_API_KEYS` (Pflicht ausserhalb Dev/Test) |

Soll das Cloud-Modell über einen lokal angemeldeten Ollama-Daemon laufen statt direkt über ollama.com: `ROUTER_CLOUD_BASE_URL=http://localhost:11434`, `ROUTER_CLOUD_MODEL=gemma4:31b-cloud`, kein API-Key.

Prompt und JSON-Schema von Entscheid 1: `src/main/resources/prompts/`.

## Tests

```bash
mvn verify
```

42 Tests: Routing-Policy, Validierung der kev-Ausgabe und die Testfälle T1.2 bis T1.8 mit WireMock (Cloud nie bei D1–D3 oder Fehlern, Cloud-Ausfall → lokal, lokaler Ausfall → 503), dazu Dry Run und X-API-Key.

## Testset gegen echte Modelle (T1.2–T1.5, Latenz)

84 synthetische Anfragen (je 7 pro Stufe in DE, FR, EN) in `testset/testset-schritt1.csv`.

```bash
ROUTER_API_KEY=dev-key python3 scripts/run_testset.py            # nur Entscheid 1 (Dry Run)
ROUTER_API_KEY=dev-key python3 scripts/run_testset.py --answer   # mit Antwortmodellen
```

Ausgabe: Genauigkeit, Konfusionsmatrix, Cloud-Leaks, Latenz von Entscheid 1 (Median, p95); Details als CSV in `results/`. Exit-Code 1, wenn eine D1–D3-Anfrage in die Cloud ginge.

## Docker

```bash
cp .env.example .env               # ROUTER_API_KEYS und OLLAMA_API_KEY setzen
docker compose up --build
```

Multi-Arch-Image (T1.10):

```bash
docker buildx build --platform linux/amd64,linux/arm64 -t llm-router:0.1.0 .
```

Im Container zeigt `OLLAMA_URL` standardmässig auf `http://host.docker.internal:11434`. Auf der DGX Spark die Adresse des dortigen Ollama setzen.

## Stack-Entscheid

Siehe [docs/stack-entscheid.md](docs/stack-entscheid.md).
