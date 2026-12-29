import { expect, test } from '@playwright/test';
import { isoDateInDays } from './support/dates';

function parsePrice(text: string): number {
  const normalized = text
    .replace(/\u00a0|\u202f|\s/g, '')
    .replace(',', '.')
    .replace(/[^\d.]/g, '');
  return Number.parseFloat(normalized);
}

test.describe('Parcours P1 — Dates fixes', () => {
  test('recherche CDG → LIS, offres triées par prix et détail complet d’une offre', async ({
    page,
  }) => {
    const departureDate = isoDateInDays(14);
    const returnDate = isoDateInDays(19);

    await page.goto('/search');
    await expect(page.getByRole('heading', { name: 'Comparez vos vols en un clic' })).toBeVisible();

    await page.locator('#origin').fill('CDG');
    await page.locator('#destination').fill('LIS');
    await page.locator('#departureDate').fill(departureDate);
    await page.locator('#returnDate').fill(returnDate);
    await page.locator('#passengers').fill('1');
    await page.locator('#maxBudget').fill('260');

    await page.getByRole('button', { name: 'Rechercher des vols' }).click();

    const results = page.getByRole('region', { name: 'Résultats de recherche' });
    await expect(results).toBeVisible();
    await expect(results.locator('.results-summary')).toContainText(
      'Paris-CDG (CDG) → Lisbonne (LIS)',
    );
    await expect(results.locator('.provider-badge')).toContainText('stub');

    const offers = results.locator('.offer-card');
    expect(await offers.count()).toBeGreaterThanOrEqual(2);

    const prices = (await results.locator('.offer-card .price').allTextContents()).map(parsePrice);
    expect(prices.length).toBeGreaterThanOrEqual(2);
    expect(prices).toEqual([...prices].sort((a, b) => a - b));

    const firstOffer = offers.first();
    await expect(firstOffer.locator('.airline-name')).toHaveText('TripMint Air');
    await expect(firstOffer.locator('.stops').first()).toHaveText('Direct');
    await expect(firstOffer.locator('.meta').first()).toContainText('2h 25');
    await expect(firstOffer.locator('.price')).toContainText(/€/);

    await firstOffer.locator('.detail-btn').click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
    await expect(dialog.getByRole('heading', { name: 'TripMint Air (TM)' })).toBeVisible();
    await expect(dialog.locator('.detail-price')).toContainText(/€/);
    await expect(dialog.locator('.slice-card')).toHaveCount(2);

    const outbound = dialog.locator('.slice-card').nth(0);
    await expect(outbound).toContainText('Aller');
    await expect(outbound).toContainText('Paris-CDG (CDG) → Lisbonne (LIS)');
    await expect(outbound).toContainText('2h 25');
    await expect(outbound).toContainText('Direct');
    await expect(outbound).toContainText('Vol TM104');
    await expect(outbound).toContainText('07:15');
    await expect(outbound).toContainText('09:40');
    await expect(outbound).toContainText('Commercialisé par TripMint Air');

    const inbound = dialog.locator('.slice-card').nth(1);
    await expect(inbound).toContainText('Retour');
    await expect(inbound).toContainText('Lisbonne (LIS) → Paris-CDG (CDG)');
    await expect(inbound).toContainText('Vol TM104R');

    await page.getByRole('button', { name: 'Fermer le détail' }).click();
    await expect(dialog).toHaveCount(0);
  });

  test('affiche une erreur fournisseur 504 claire à l’écran (route sandbox timeout)', async ({
    page,
  }) => {
    await page.goto('/search?dev=1');

    await page.getByRole('button', { name: /Outils de test/ }).click();
    await page.getByRole('button', { name: 'STN → LHR (Timeout 504)' }).click();

    const errorState = page.locator('section.state-error[role="alert"]');
    await expect(errorState).toBeVisible();
    await expect(
      errorState.getByRole('heading', { name: 'Impossible de récupérer les offres' }),
    ).toBeVisible();
    await expect(errorState).toContainText(
      'Le fournisseur de vols a mis trop de temps à répondre (504). Veuillez réessayer.',
    );
    await expect(errorState.getByRole('button', { name: 'Réessayer' })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Résultats de recherche' })).toHaveCount(0);
  });
});
