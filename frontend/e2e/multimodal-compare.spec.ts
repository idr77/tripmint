import { expect, test } from '@playwright/test';
import { isoDateInDays } from './support/dates';

test.describe('Parcours P4 (EPIC-F4) — Comparateur Avion / Train, Hébergement & Scoring', () => {
  test('US-F10/F11/F12 : compare avion + train avec hébergement, filtre budget et tri par score', async ({
    page,
  }) => {
    const departureDate = isoDateInDays(25);
    const returnDate = isoDateInDays(29);

    await page.goto('/search');
    await page.getByRole('tab', { name: /Avion · Train · Bus · Séjour/ }).click();
    await expect(page.getByRole('heading', { name: /Recherche unifiée/ })).toBeVisible();

    await page.locator('#compare-origin').fill('PAR');
    await page.locator('#compare-destination').fill('LON');
    await page.locator('#compare-departure').fill(departureDate);
    await page.locator('#compare-return').fill(returnDate);
    await page.locator('#compare-passengers').fill('1');
    await page.locator('#compare-sort').selectOption('BALANCED');
    await page.getByRole('button', { name: 'Comparer' }).click();

    // US-F10: Avion et Train présents dans les résultats.
    const options = page.locator('.option-card');
    await expect(options.first()).toBeVisible();
    await expect(page.locator('.option-card .mode-badge', { hasText: 'Train' }).first()).toBeVisible();
    await expect(page.locator('.option-card .mode-badge', { hasText: 'Avion' }).first()).toBeVisible();

    // US-F11: Estimation hébergement incluse (4 nuits à LON = 380 €).
    await expect(options.first()).toContainText('Hôtel centre (4 nuits)');
    await expect(options.first()).toContainText('Séjour');

    // US-F12: Score / 100 affiché et recalculé selon le mode de tri.
    await expect(options.first().locator('.score-pill')).toContainText(/Score \d+\.\d \/ 100/);

    const totalBeforeFilter = await options.count();

    // Filtre budget strict (transport + hébergement) : un budget très bas écarte toutes les offres.
    await page.locator('#compare-budget').fill('200');
    await page.getByRole('button', { name: 'Comparer' }).click();
    await expect(page.locator('.state-empty')).toContainText('Aucune option sous votre budget');
    await expect(page.locator('.compare-summary')).toContainText(
      `${totalBeforeFilter} écartée(s) par le budget`,
    );

    // Sans filtre budget et tri FASTEST : l'option la plus rapide remonte avec un score de 100.0.
    await page.locator('#compare-budget').fill('');
    await page.locator('#compare-sort').selectOption('FASTEST');
    await page.getByRole('button', { name: 'Comparer' }).click();
    await expect(options.first().locator('.score-pill')).toContainText('Score 100.0 / 100');
  });
});
