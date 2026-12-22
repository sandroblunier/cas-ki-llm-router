// Entwicklungsserver (npm start): übernimmt die Rolle des nginx-Proxys.
// Standard passt zu «mvn quarkus:dev»; abweichende Werte als Umgebungsvariablen.
const target = process.env.ROUTER_URL ?? 'http://127.0.0.1:8080';
const apiKey = process.env.ROUTER_API_KEY ?? 'dev-key';

export default {
  '/api/route': {
    target,
    rewrite: () => '/route',
    headers: { 'X-API-Key': apiKey },
    // Schlechtester Fall im Router: 15 s Entscheid + 120 s Cloud + 120 s lokal
    timeout: 300_000,
    proxyTimeout: 300_000,
  },
};
