import { expect, test } from '@playwright/test';
import { isoDateInDays } from './support/dates';

function parsePrice(text: string): number {
  const normalized = text
    .replace(/\u00a0|\u202f|\s/g, '')
    .replace(',', '.')
    .replace(/[^\d.]/g, '');
  return Number.parseFloat(normalized);
}

test.describe('Parcours P2 — Dates flexibles', () => {
  test('explore PAR → LIS sur une fenêtre de 6 créneaux, détail puis toutes les offres', async ({
    page,
  }) => {
    const windowStartDate = isoDateInDays(14);
    const windowEndDate = isoDateInDays(24);

    await page.goto('/search');
    await page.getByRole('tab', { name: 'Dates flexibles' }).click();
    await expect(page.locator('#flex-origin')).toBeVisible();

    await page.locator('#flex-origin').fill('PAR');
    await page.locator('#flex-destination').fill('LIS');
    await page.locator('#windowStartDate').fill(windowStartDate);
    await page.locator('#windowEndDate').fill(windowEndDate);
    await page.locator('#stayDurationDays').fill('5');
    await page.locator('#flex-maxBudget').fill('300');

    const preview = page.locator('.slot-preview-bar');
    await expect(preview).toContainText('6');
    await expect(preview).toContainText('créneaux à explorer');

    await page.getByRole('button', { name: 'Explorer les créneaux' }).click();

    const flexibleResults = page.getByRole('region', {
      name: 'Créneaux flexibles triés par prix',
    });
    await expect(flexibleResults).toBeVisible();
    await expect(flexibleResults.locator('.results-summary')).toContainText('6 créneaux retenus');
    await expect(flexibleResults.locator('.results-summary')).toContainText('6 explorés');
    await expect(flexibleResults.locator('.results-summary')).toContainText(
      'Paris (PAR) → Lisbonne (LIS)',
    );

    const slots = flexibleResults.locator('.slot-card');
    await expect(slots).toHaveCount(6);

    const prices = (await flexibleResults.locator('.slot-card .price').allTextContents()).map(
      parsePrice,
    );
    expect(prices).toEqual([...prices].sort((a, b) => a - b));

    const firstSlot = slots.first();
    await expect(firstSlot.locator('.best-price-badge')).toHaveText('Meilleur prix');
    await expect(firstSlot.locator('.slot-dates')).toContainText('5 jours');
    await expect(firstSlot.locator('.airport-pill')).toHaveText(/Paris-Orly \(ORY\) → Lisbonne \(LIS\)/);
    await expect(firstSlot.locator('.airline-name')).not.toBeEmpty();
    await expect(firstSlot.locator('.savings-badge')).toContainText('sous budget');

    await firstSlot.locator('.detail-btn').click();
    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
    await expect(dialog.locator('.slice-card')).toHaveCount(2);
    await expect(dialog).toContainText('Aller');
    await expect(dialog).toContainText('Retour');
    await expect(dialog).toContainText('Vol TM104');
    await page.getByRole('button', { name: 'Fermer le détail' }).click();
    await expect(dialog).toHaveCount(0);

    const allOffersButton = firstSlot.locator('.all-offers-btn');
    await expect(allOffersButton).toContainText('Voir toutes les offres (3)');
    await allOffersButton.click();

    const fixedResults = page.getByRole('region', { name: 'Résultats de recherche' });
    await expect(fixedResults).toBeVisible();
    await expect(fixedResults.locator('.results-summary')).toContainText(
      'Paris (PAR) → Lisbonne (LIS)',
    );
    await expect(fixedResults.locator('.offer-card')).toHaveCount(3);
    await expect(page.getByRole('tab', { name: 'Dates fixes' })).toHaveAttribute(
      'aria-selected',
      'true',
    );
  });
});
