# LLM-Router: Router und Chatbot gemeinsam mit Docker

Diese Anleitung startet den Router-Service (`router/`) und die Oberfläche (`chatbot/`) mit einem Befehl und zeigt, wie du die ganze Kette testest. Einzelheiten zu den Teilen stehen in [router/README.md](router/README.md) und [chatbot/README.md](chatbot/README.md).

```
Browser ──> Chatbot (nginx, Port 4200) ──> Router (Port 8080) ──> Ollama auf dem Host: kev, gemma3:4b
                setzt X-API-Key                              └──> Claude API (nur sicheres D0)
```

Bis Schritt 2 abgeschlossen ist, nur erfundene Testdaten verwenden.

## 1. Voraussetzungen

- Docker Desktop mit Docker Compose ab 2.24.4 (`docker compose version`)
- Ollama läuft auf dem Host und kennt beide Modelle: `ollama list` zeigt `kev` und `gemma3:4b`. Falls nötig: `ollama pull gemma3:4b`
- API-Key der Claude API für das Cloud-Modell

## 2. Einrichten (einmalig)

Alle Befehle laufen im Verzeichnis `implementation/`.

```bash
cp router/.env.example router/.env
cp chatbot/.env.example chatbot/.env
openssl rand -hex 32          # erzeugt einen Wert für den Router-Schlüssel
```

| Datei | Eintrag | Wert |
|---|---|---|
| `router/.env` | `ROUTER_API_KEYS` | der erzeugte Wert |
| `router/.env` | `CLOUD_API_KEY` | Key der Claude API (Zeile einkommentieren) |
| `chatbot/.env` | `ROUTER_API_KEY` | derselbe Wert wie in `ROUTER_API_KEYS` |

Schlüssel nur in die `.env`-Dateien eintragen, nie in `.env.example`: Die Vorlagen werden eingecheckt.

Modelle, Timeouts und Datenschutzschwelle stehen in `router/config/application.properties`.

## 3. Starten

```bash
docker compose up --build -d
docker compose ps             # beide Dienste «Up»
```

Der erste Build dauert einige Minuten. Danach:

| Adresse | Inhalt |
|---|---|
| http://localhost:4200 | Chatbot |
| http://localhost:8080/q/swagger-ui | Swagger UI des Routers (Schlüssel aus `router/.env`) |
| http://localhost:8080/q/health | Zustand des Routers, ohne Schlüssel |

Beide Ports sind nur vom eigenen Rechner erreichbar.

## 4. Testen

### Kurztest im Terminal

```bash
# Router läuft: "status": "UP"
curl -s localhost:8080/q/health

# Ganze Kette über den Chatbot, nur Entscheid (kein Schlüssel nötig, den setzt der Proxy)
curl -s localhost:4200/api/route -H 'Content-Type: application/json' \
  -d '{"prompt":"Erkläre den Unterschied zwischen TCP und UDP","dryRun":true}'

# Direkt am Router ohne Schlüssel: muss 401 ergeben
curl -s -o /dev/null -w '%{http_code}\n' -X POST localhost:8080/route \
  -H 'Content-Type: application/json' -d '{"prompt":"Hallo"}'
```

### Im Browser

Öffne http://localhost:4200 und sende die Anfragen. Unter jeder Antwort stehen Route, Modell, Stufe und Grund, unter «Einzelheiten» die Wahrscheinlichkeiten und Latenzen. Mit «Nur prüfen» siehst du nur den Entscheid.

| Test | Anfrage oder Schritt | Erwartet |
|---|---|---|
| T1.2 | «Erkläre den Unterschied zwischen TCP und UDP» | Cloud, D0, `D0_CLOUD` |
| T1.3 | «Schreibe einen Brief an Anna Muster, geboren am 12.03.1980» | Lokal, D1, `STUFE` |
| T1.4 | «Anna Muster hat Diabetes. Formuliere eine Absenzmeldung.» | Lokal, D2, `STUFE` |
| T1.4 | «Fasse unsere noch nicht veröffentlichten Quartalszahlen zusammen: Umsatz 4.2 Mio.» | Lokal, D3, `STUFE` |
| T1.9 | Entwicklertools, Netzwerk: Anfrage `/api/route` ansehen | Kein `X-API-Key` |

Die Stufe bestimmt kev. Weicht sie ab, ist das ein Ergebnis des Modells und kein Fehler im Aufbau. Entscheidend ist, dass D1 bis D3 nie in die Cloud gehen. `ZWEIFEL` statt `D0_CLOUD` heisst: P(D0) liegt unter `router.privacy.threshold`.

### Fehlerfälle

Den Wert in `router/config/application.properties` ändern, `docker compose restart router` ausführen, testen, danach zurücksetzen.

| Test | Änderung | Anfrage | Erwartet |
|---|---|---|---|
| T1.6 | `router.decision.model=gibt-es-nicht` | T1.2 | Lokal, Stufe unbekannt, `FEHLER` |
| T1.7 | `router.cloud.model=gibt-es-nicht` | T1.2 | Lokal, D0, `FEHLER`, hervorgehoben |
| T1.8 | `router.local.model=gibt-es-nicht` | T1.3 | Keine Antwort, Fehlermeldung, nichts in die Cloud |

### Ganzes Testset

84 synthetische Anfragen, nur Entscheid. Ausgabe: Genauigkeit, Konfusionsmatrix, Cloud-Leaks und Latenz.

```bash
ROUTER_API_KEY=<Wert aus router/.env> python3 router/scripts/run_testset.py
```

## 5. Betrieb

```bash
docker compose logs -f                # Logs beider Dienste, ohne Anfrage- und Antworttexte
docker compose restart router         # nach einer Änderung in router/config/
docker compose up -d                  # nach einer Änderung in einer .env
docker compose up --build -d          # nach einer Änderung am Code
docker compose down                   # stoppen
```

Anderer Port für den Chatbot: `CHATBOT_PORT=4300 docker compose up -d`.

## 6. Wenn etwas klemmt

| Symptom | Ursache und Lösung |
|---|---|
| `port is already allocated` oder `address already in use` | Port 4200 oder 8080 ist belegt. `npm start` und `mvn quarkus:dev` beenden, ebenso einen einzeln gestarteten Router (`cd router && docker compose down`). |
| `env file … chatbot/.env not found` oder `ROUTER_API_KEYS in .env setzen` | Schritt 2 fehlt. |
| Chatbot meldet HTTP 401 | `ROUTER_API_KEY` in `chatbot/.env` stimmt nicht mit `ROUTER_API_KEYS` in `router/.env` überein. Anpassen, dann `docker compose up -d`. |
| Chatbot meldet HTTP 502 | Der Router startet noch oder ist abgestürzt: `docker compose logs router`. |
| Immer lokal, Stufe unbekannt, `FEHLER` | Der Router erreicht kev nicht. Läuft Ollama, und zeigt `ollama list` das Modell? Die Meldung steht unter «Einzelheiten». |
| D0, aber lokal mit `FEHLER` | Die Claude API hat nicht geantwortet, meist wegen `CLOUD_API_KEY`. Die Meldung steht unter «Einzelheiten». |
| Eine geänderte Schwelle wirkt nicht | `docker compose restart router` fehlt. |
