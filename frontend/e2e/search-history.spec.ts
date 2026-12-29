import { expect, test } from '@playwright/test';
import { isoDateInDays } from './support/dates';

const PASSWORD = 'StrongPassword123!';

test.describe('Extension V2.1 (US-F14 / US-T21) — Historique des recherches', () => {
  test('recherche anonyme exclue, recherche connectée listée, relancée puis supprimée', async ({
    page,
  }) => {
    test.setTimeout(120_000);

    const uniqueSuffix = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const email = `e2e-history-${uniqueSuffix}@tripmint.dev`;
    const displayName = 'E2E Historique';
    const departureDate = isoDateInDays(21);
    const returnDate = isoDateInDays(26);

    // 1. Recherche anonyme (ne doit pas apparaître dans l'historique du futur compte).
    await page.goto('/search');
    await page.locator('#origin').fill('CDG');
    await page.locator('#destination').fill('ROM');
    await page.locator('#departureDate').fill(departureDate);
    await page.locator('#returnDate').fill(returnDate);
    await page.getByRole('button', { name: 'Rechercher des vols' }).click();
    await expect(page.getByRole('region', { name: 'Résultats de recherche' })).toBeVisible();

    // 2. Inscription d'un nouvel utilisateur.
    await page.goto('/register');
    await page.locator('#register-display-name').fill(displayName);
    await page.locator('#register-email').fill(email);
    await page.locator('#register-password').fill(PASSWORD);
    await page.getByRole('button', { name: "S'inscrire" }).click();
    await expect(page).toHaveURL(/\/$/);

    // 3. Recherche connectée (dates fixes + budget max).
    await page.locator('#origin').fill('CDG');
    await page.locator('#destination').fill('LIS');
    await page.locator('#departureDate').fill(departureDate);
    await page.locator('#returnDate').fill(returnDate);
    await page.locator('#maxBudget').fill('320');
    await page.getByRole('button', { name: 'Rechercher des vols' }).click();
    await expect(page.getByRole('region', { name: 'Résultats de recherche' })).toBeVisible();

    // 4. Vérification de /history : seule la recherche connectée apparaît.
    const mainNav = page.getByRole('navigation', { name: 'Navigation principale' });
    await mainNav.locator('.account-trigger').click();
    await mainNav.getByRole('menuitem', { name: 'Historique' }).click();
    await expect(page).toHaveURL(/\/history$/);

    const historyCards = page.locator('.history-card');
    await expect(historyCards).toHaveCount(1);
    await expect(historyCards.first()).toContainText('Paris-CDG (CDG) → Lisbonne (LIS)');
    await expect(historyCards.first()).toContainText('Dates fixes');
    await expect(historyCards.first()).not.toContainText('Rome (ROM)');

    // 5. Relancer pré-remplit le formulaire de recherche.
    await historyCards.first().getByRole('button', { name: 'Relancer' }).click();
    await expect(page).toHaveURL(/\/\?mode=fixed/);
    await expect(page.locator('#origin')).toHaveValue('Paris-CDG (CDG)');
    await expect(page.locator('#destination')).toHaveValue('Lisbonne (LIS)');
    await expect(page.locator('#departureDate')).toHaveValue(departureDate);
    await expect(page.locator('#returnDate')).toHaveValue(returnDate);
    await expect(page.locator('#maxBudget')).toHaveValue('320');

    // 6. Suppression confirmée depuis /history.
    await mainNav.locator('.account-trigger').click();
    await mainNav.getByRole('menuitem', { name: 'Historique' }).click();
    await expect(page).toHaveURL(/\/history$/);
    const card = page.locator('.history-card').first();
    await card.getByRole('button', { name: 'Supprimer' }).click();
    await card.getByRole('button', { name: 'Confirmer' }).click();

    await expect(page.locator('.history-card')).toHaveCount(0);
    await expect(page.locator('.state-empty')).toContainText('Aucune recherche récente');
  });
});
