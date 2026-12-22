import { expect, Page, test } from '@playwright/test';

const API_KEY = 'e2e-geheimer-schluessel';

async function ask(page: Page, text: string) {
  await page.getByLabel('Anfrage').fill(text);
  await page.getByRole('button', { name: 'Senden' }).click();
}

const last = (page: Page) => page.locator('app-exchange').last();

test.beforeEach(async ({ page }) => {
  await page.goto('/');
});

test('T1.2 unkritische Anfrage: Cloud mit Stufe, Modell und Grund', async ({ page }) => {
  await ask(page, 'Erkläre den Unterschied zwischen TCP und UDP');
  const info = last(page).locator('app-routing-info');
  await expect(info.locator('.route')).toContainText('Cloud');
  await expect(info).toContainText('claude-sonnet-5');
  await expect(info).toContainText('D0_CLOUD');
  await expect(info.getByRole('img', { name: 'Datenschutzstufe D0, Unkritisch' })).toBeVisible();
});

test('T1.3 Personendaten: lokal mit Grund STUFE', async ({ page }) => {
  await ask(page, 'Brief für Anna Muster, AHV 756.0000.0000.00');
  const info = last(page).locator('app-routing-info');
  await expect(info.locator('.route')).toHaveText(/Lokal\s*gemma3:4b/);
  await expect(info).toContainText('Personendaten');
  await expect(info).toContainText('STUFE');
});

test('T1.5 Grenzfall: lokal mit Grund ZWEIFEL, Einzelheiten aufklappbar', async ({ page }) => {
  await ask(page, 'Zweifel');
  const info = last(page).locator('app-routing-info');
  await expect(info).toContainText('ZWEIFEL');
  await info.getByRole('button', { name: 'Einzelheiten' }).click();
  await expect(info).toContainText('94.9 %');
  await expect(info).toContainText('P(D0) = 0.9496 unter Schwelle 0.95');
});

test('T1.6 Prüfung fehlgeschlagen: lokal, Stufe unbekannt, hervorgehoben', async ({ page }) => {
  await ask(page, 'Prüfungsfehler');
  const info = last(page).locator('app-routing-info');
  await expect(info).toContainText('Die Datenschutzprüfung ist fehlgeschlagen');
  await expect(info).toHaveClass(/problem/);
  await expect(info.getByRole('img', { name: 'Datenschutzstufe unbekannt' })).toBeVisible();
});

test('T1.7 Cloud-Ausfall: Antwort lokal, Fallback hervorgehoben', async ({ page }) => {
  await ask(page, 'Cloudausfall');
  await expect(last(page).locator('.answer')).toContainText('Antwort des lokalen Modells');
  const info = last(page).locator('app-routing-info');
  await expect(info).toContainText('Cloud-Modell hat keine Antwort geliefert');
  await expect(info).toHaveClass(/problem/);
});

test('T1.8 lokales Modell nicht verfügbar: Fehlerstatus, keine Antwort', async ({ page }) => {
  await ask(page, 'Totalausfall');
  await expect(last(page)).toContainText('nicht in die Cloud gesendet');
  await expect(last(page).locator('.answer')).toHaveCount(0);
});

test('T1.9 API-Schlüssel ist im Browser nicht sichtbar', async ({ page }) => {
  const seen: string[] = [];
  page.on('request', (r) => seen.push(JSON.stringify(r.headers()), r.postData() ?? ''));
  page.on('response', async (r) => {
    seen.push(JSON.stringify(r.headers()), await r.text().catch(() => ''));
  });
  await page.reload();
  await ask(page, 'Hallo');
  await expect(last(page).locator('app-routing-info')).toBeVisible();
  seen.push(await page.content());
  seen.push(await page.evaluate(() => JSON.stringify({ ...localStorage, ...sessionStorage })));
  const all = seen.join('\n');
  expect(all).toContain('D0_CLOUD'); // Aufzeichnung enthält die Antwort wirklich
  expect(all).not.toContain(API_KEY);
  expect(all.toLowerCase()).not.toContain('x-api-key');
});

test('Markdown wird formatiert, Bilder und Skripte bleiben draussen', async ({ page }) => {
  const external: string[] = [];
  page.on('request', (r) => r.url().includes('evil.example') && external.push(r.url()));
  await ask(page, 'Erkläre TCP');
  const answer = last(page).locator('.answer');
  await expect(answer.locator('strong')).toHaveText('verbindungsorientiert');
  await expect(answer.locator('table')).toBeVisible();
  await expect(answer.locator('img, script')).toHaveCount(0);
  await expect(answer).toContainText('[Bild blockiert: Spion]');
  await expect(answer.getByRole('link')).toHaveAttribute('rel', 'noopener noreferrer');
  expect(external).toEqual([]);
  expect(await page.evaluate(() => 'hacked' in window)).toBe(false);
});

test('Nur prüfen: Entscheid ohne Antwort', async ({ page }) => {
  await page.getByRole('switch', { name: 'Nur prüfen' }).click();
  await page.getByLabel('Anfrage').fill('Hallo');
  await page.getByRole('button', { name: 'Prüfen', exact: true }).click();
  await expect(last(page)).toContainText('Ginge in die Cloud');
  await expect(last(page).locator('.answer')).toHaveCount(0);
});

test('Falscher Schlüssel im Proxy: verständliche Meldung', async ({ page }) => {
  await ask(page, 'Schlüsselfehler');
  await expect(last(page).getByRole('alert')).toContainText('ROUTER_API_KEY');
});

test('Abbrechen gibt die Eingabe wieder frei', async ({ page }) => {
  await ask(page, 'Langsam');
  await expect(last(page).getByRole('status')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Senden' })).toHaveCount(0);
  await page.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(last(page)).toContainText('Abgebrochen');
  await ask(page, 'Hallo');
  await expect(last(page).locator('app-routing-info')).toBeVisible();
});

test('Enter sendet, Shift+Enter bricht um; nur die aktuelle Nachricht geht an den Router', async ({
  page,
  request,
}) => {
  const input = page.getByLabel('Anfrage');
  await input.fill('Erste Nachricht 4711');
  await input.press('Enter');
  await expect(last(page).locator('app-routing-info')).toBeVisible();
  await input.fill('Zweite');
  await input.press('Shift+Enter');
  await input.pressSequentially('Zeile 4711');
  await input.press('Enter');
  await expect(page.locator('app-routing-info')).toHaveCount(2);

  const seen = await (await request.get('http://127.0.0.1:8099/seen')).json();
  expect(seen).toContainEqual({ prompt: 'Erste Nachricht 4711', dryRun: false });
  expect(seen).toContainEqual({ prompt: 'Zweite\nZeile 4711', dryRun: false });
});

test('Verlauf verschwindet beim Leeren und beim Neuladen', async ({ page }) => {
  await ask(page, 'Hallo');
  await expect(last(page).locator('app-routing-info')).toBeVisible();
  await page.getByRole('button', { name: 'Verlauf leeren' }).click();
  await expect(page.locator('app-exchange')).toHaveCount(0);
  await ask(page, 'Hallo');
  await expect(last(page).locator('app-routing-info')).toBeVisible();
  await page.reload();
  await expect(page.locator('app-exchange')).toHaveCount(0);
});
