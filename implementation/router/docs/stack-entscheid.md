# Stack-Entscheid Router-Service (Realisierungsschritt 1)

Stand: 21.12.2026. Gilt ab Schritt 2 verbindlich (Realisierungsplan, Abschnitt 3.4; schliesst offenen Punkt 12 für den Bereich Backend und Modellanbindung).

## Entscheide je Bereich

| Bereich | Entscheid | Begründung |
|---|---|---|
| Backend / Router | Java 25 (LTS), Quarkus 3.40, Maven | Vorgegeben. Java 25 statt 26, weil 25 ein LTS-Release ist. LiteLLM (Python) verworfen: Der Router soll die Routing-Logik vollständig im eigenen Code halten; ein Proxy-Framework wie LiteLLM bringt eigene Routing- und Fallback-Logik mit, die genau das verwischt. |
| Modellanbindung | Eigener schlanker Adapter über den Quarkus REST Client gegen die Ollama-API (`/api/chat` und `/v1/systemone`) | Alle drei Modelle laufen über Ollama: kev als System-One-Entscheidungsmodell über `POST /v1/systemone` (choice-Frage, Wahrscheinlichkeiten je Option direkt vom Modell), gemma3:4b und gemma4:31b-cloud über `POST /api/chat`; das Cloud-Modell läuft standardmässig über den lokalen, bei ollama.com angemeldeten Daemon, alternativ direkt über https://ollama.com mit API-Key. Ein Adapter genügt; Timeouts, Fehler und Header sind direkt kontrolliert. |
| Chatbot | offen (nicht Teil dieses Durchstichs) | Angular vs. Streamlit wird mit dem Chatbot entschieden. |
| Deployment | Docker-Image (JVM, eclipse-temurin:25-jre), Multi-Arch ARM64/AMD64 via `docker buildx`, Docker Compose | JVM statt Native Image: einfacher Multi-Arch-Build, Startzeit ist für einen Dienst unkritisch. |
| Tests | JUnit 5, Quarkus Test, REST Assured, WireMock | Routing und Fallbacks werden mit gemockten Modellen geprüft; keine echten Modelle in der CI nötig. |

## Bewertete Alternativen für die Modellanbindung

| Kriterium (Plan, Tabelle 5) | Eigener Adapter (gewählt) | Quarkus LangChain4j | Hybrid |
|---|---|---|---|
| Kontrolle über die Routing-Logik | Vollständig, jeder Aufruf explizit | AI Services verbergen Aufrufe, Retries und Fehlerbehandlung teilweise | Gut |
| Anbindung der Modelle | Ein Interface, eine Klasse | Je Provider eine Extension, viel Konfiguration | Zwei Wege parallel |
| Strukturierte Ausgabe / Wahrscheinlichkeiten | System One (`/v1/systemone`) direkt ansprechbar | keine Unterstützung für System One; eigener Code nötig | wie eigener Adapter |
| Testbarkeit | WireMock auf HTTP-Ebene, einfach | möglich, mehr Setup | mittel |
| Weiterführend (Schritte 2–4) | Tika, POI, DB unabhängig vom Adapter | dito, dazu RAG/Tools, die hier nicht gebraucht werden | dito |
| Wartbarkeit | Wenig Code, keine Framework-Upgrades | Schnelle Releasefolge (2.x), Breaking Changes möglich | zwei Konzepte |

**Claude API (Stand 22.12.2026):** Das Cloud-Modell ist auf Claude Sonnet 5 umgestellt. Dafür gibt es einen zweiten Adapter hinter derselben Schnittstelle `AnswerModel`, der das offizielle Anthropic-Java-SDK (`com.anthropic:anthropic-java`) verwendet; die Auswahl erfolgt mit `router.cloud.provider`. Der Datenschutzentscheid bleibt unverändert im eigenen Code.

**Wann LangChain4j nachziehen?** Falls später ein Cloud-Anbieter ohne Ollama-kompatible API (z. B. Anthropic oder OpenAI direkt, offener Punkt 7) dazukommt, kann für das Cloud-Modell ein zweiter Adapter ergänzt werden: entweder ebenfalls schlank per REST Client oder mit dem LangChain4j-`ChatModel` hinter derselben Schnittstelle. Der Datenschutzentscheid bleibt in jedem Fall im eigenen Code.

## Offen bis zum Abschluss von Schritt 1

- Latenz von Entscheid 1 auf der Zielhardware messen (`scripts/run_testset.py`) und das Start-Timeout von 15 s anpassen (offener Punkt 13).
- Formulierung der choice-Frage (Anweisung und Kriterien D0–D3) am Testset prüfen; entscheiden, ob PII-Arten über zusätzliche noul-Fragen erhoben werden (kostet Latenz).
- Multi-Arch-Build auf ARM64 (DGX Spark) und AMD64 nachweisen (T1.10).
