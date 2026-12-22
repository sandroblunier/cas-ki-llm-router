// Simulierter Router für die Playwright-Tests. Antwortet je nach Stichwort im Text.
import { createServer } from 'node:http';

const PORT = Number(process.env.PORT ?? 8099);
const API_KEY = process.env.ROUTER_API_KEY ?? 'e2e-geheimer-schluessel';

const probabilities = {
  D0: { D0: 0.98, D1: 0.01, D2: 0.005, D3: 0.005 },
  ZWEIFEL: { D0: 0.9496, D1: 0.04, D2: 0.0054, D3: 0.005 },
  D1: { D0: 0.03, D1: 0.94, D2: 0.02, D3: 0.01 },
};

const answerMarkdown = `TCP ist **verbindungsorientiert**, UDP nicht.

| Merkmal | TCP | UDP |
| --- | --- | --- |
| Reihenfolge | garantiert | nicht garantiert |

\`\`\`
SYN → SYN/ACK → ACK
\`\`\`

![Spion](https://evil.example/leak.png) <img src="https://evil.example/raw.png"> <script>window.hacked = true</script>
[Mehr dazu](https://example.org/tcp)`;

const seen = [];

function decide(prompt, dryRun) {
  const base = {
    id: 'b7d2c1f0-0000-4000-8000-000000000001',
    status: dryRun ? 'DRY_RUN' : 'ANSWERED',
    timings: dryRun
      ? { decisionMs: 640, totalMs: 641 }
      : { decisionMs: 640, answerMs: 3100, totalMs: 3741 },
  };
  const local = { target: 'LOCAL_COMPLEX', model: 'gemma3:4b' };
  const reasons = (reason, p, detail) => ({
    reason,
    detail,
    ...(p && {
      cloudProbability: p.D0,
      privacyConfidence: 0.8,
      piiTypes: [],
      privacyProbabilities: p,
    }),
  });
  const answer = dryRun ? undefined : 'Antwort des lokalen Modells.';

  if (prompt.includes('AHV'))
    return {
      ...base,
      ...local,
      privacyLevel: 'D1',
      reasons: reasons('STUFE', probabilities.D1),
      answer,
    };
  if (prompt.includes('Zweifel'))
    return {
      ...base,
      ...local,
      privacyLevel: 'D0',
      answer,
      reasons: reasons('ZWEIFEL', probabilities.ZWEIFEL, 'P(D0) = 0.9496 unter Schwelle 0.95'),
    };
  if (prompt.includes('Cloudausfall'))
    return {
      ...base,
      ...local,
      privacyLevel: 'D0',
      answer,
      reasons: reasons('FEHLER', probabilities.D0, 'claude-sonnet-5: HTTP 529'),
    };
  if (prompt.includes('Prüfungsfehler'))
    return {
      ...base,
      ...local,
      answer,
      reasons: reasons('FEHLER', null, 'kev: Timeout nach 15 s'),
    };
  if (prompt.includes('Totalausfall'))
    return {
      ...base,
      ...local,
      status: 'ERROR',
      privacyLevel: 'D1',
      reasons: reasons('FEHLER', probabilities.D1, 'gemma3:4b: Verbindung abgelehnt'),
    };
  return {
    ...base,
    privacyLevel: 'D0',
    target: 'CLOUD',
    model: 'claude-sonnet-5',
    reasons: reasons('D0_CLOUD', probabilities.D0),
    answer: dryRun ? undefined : answerMarkdown,
  };
}

createServer((req, res) => {
  const json = (status, body) => {
    res.writeHead(status, { 'Content-Type': 'application/json;charset=UTF-8' });
    res.end(JSON.stringify(body));
  };
  if (req.url === '/seen') return json(200, seen);
  if (req.url === '/health') return json(200, {});
  let raw = '';
  req.on('data', (chunk) => (raw += chunk));
  req.on('end', () => {
    if (req.url !== '/route' || req.method !== 'POST') return json(404, {});
    if (req.headers['x-api-key'] !== API_KEY)
      return json(401, { error: 'X-API-Key fehlt oder ist ungültig' });
    const body = JSON.parse(raw);
    seen.push(body);
    if (body.prompt.includes('Schlüsselfehler')) return json(401, { error: 'ungültig' });
    const response = decide(body.prompt, body.dryRun);
    const delay = body.prompt.includes('Langsam') ? 8000 : 150;
    setTimeout(() => json(response.status === 'ERROR' ? 503 : 200, response), delay);
  });
}).listen(PORT, '127.0.0.1');
