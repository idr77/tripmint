import { expect, test } from '@playwright/test';
import { isoDateInDays } from './support/dates';

const PASSWORD = 'StrongPassword123!';

test.describe('Parcours P3 — Inscription, favori et alerte', () => {
  test('inscription → recherche → favori suivi → alerte déclenchée par le scheduler', async ({
    page,
    request,
  }) => {
    test.setTimeout(120_000);

    const uniqueSuffix = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const email = `e2e-${uniqueSuffix}@tripmint.dev`;
    const displayName = 'E2E Voyageur';
    const favoriteLabel = `E2E Lisbonne ${uniqueSuffix}`;
    const departureDate = isoDateInDays(14);
    const returnDate = isoDateInDays(19);

    // 1. Inscription d'un nouvel utilisateur (redirection automatique vers la recherche).
    await page.goto('/register');
    await page.locator('#register-display-name').fill(displayName);
    await page.locator('#register-email').fill(email);
    await page.locator('#register-password').fill(PASSWORD);
    await page.getByRole('button', { name: "S'inscrire" }).click();

    await expect(page).toHaveURL(/\/$/);
    await expect(page.locator('.nav-user')).toHaveText(displayName);
    await expect(page.getByRole('button', { name: 'Déconnexion' })).toBeVisible();

    // 2. Recherche à dates fixes avec dates futures dynamiques.
    await page.locator('#origin').fill('CDG');
    await page.locator('#destination').fill('LIS');
    await page.locator('#departureDate').fill(departureDate);
    await page.locator('#returnDate').fill(returnDate);
    await page.locator('#maxBudget').fill('260');
    await page.getByRole('button', { name: 'Rechercher des vols' }).click();

    await expect(page.getByRole('region', { name: 'Résultats de recherche' })).toBeVisible();

    // 3. Enregistrement du favori avec un prix cible toujours atteignable par le stub.
    await page.getByRole('button', { name: /Suivre ce trajet/ }).click();
    const followPanel = page.locator('.follow-panel');
    await expect(followPanel).toBeVisible();
    await expect(page.locator('#follow-label')).toHaveValue('CDG → LIS');
    await page.locator('#follow-label').fill(favoriteLabel);
    await page.locator('#follow-target-price').fill('250');
    await followPanel.getByRole('button', { name: 'Enregistrer le favori' }).click();
    await expect(page.locator('.follow-success')).toContainText('Favori enregistré');

    // 4. Le favori apparaît sur /saved-searches.
    const mainNav = page.getByRole('navigation', { name: 'Navigation principale' });
    await mainNav.getByRole('link', { name: 'Mes favoris' }).click();
    await expect(page).toHaveURL(/\/saved-searches$/);
    const savedCard = page.locator('.saved-card').filter({ hasText: favoriteLabel });
    await expect(savedCard).toBeVisible();
    await expect(savedCard).toContainText('CDG → LIS');
    await expect(savedCard).toContainText('Dates fixes');
    await expect(savedCard).toContainText('Actif');
    await expect(savedCard.locator('.saved-metrics')).toContainText(/250,00\s*€/);

    // 5. Le scheduler (cron E2E toutes les 2 s) évalue le favori via le stub et crée l'alerte.
    const token = await page.evaluate(() => localStorage.getItem('tripmint.accessToken'));
    expect(token).toBeTruthy();

    await expect
      .poll(
        async () => {
          const response = await request.get('/api/v1/alerts', {
            headers: { Authorization: `Bearer ${token}` },
          });
          if (!response.ok()) {
            return -1;
          }
          const body = (await response.json()) as { unreadCount: number };
          return body.unreadCount;
        },
        { timeout: 45_000, intervals: [500, 1000, 2000] },
      )
      .toBeGreaterThan(0);

    // 6. Rafraîchissement du favori : dernier prix renseigné + badge d'alerte non lue.
    await page.reload();
    const checkedCard = page.locator('.saved-card').filter({ hasText: favoriteLabel });
    await expect(checkedCard.locator('.alert-badge')).toContainText('1 alerte');
    await expect(checkedCard.locator('.saved-metrics')).toContainText(
      /Dernier prix\s*:\s*\d+,\d{2}/,
    );

    // 7. La page /alerts et la cloche affichent l'alerte non lue, puis son marquage lu.
    await mainNav.getByRole('link', { name: /Alertes/ }).click();
    await expect(page).toHaveURL(/\/alerts$/);
    const alertCard = page.locator('.alert-card').filter({ hasText: favoriteLabel });
    await expect(alertCard).toBeVisible();
    await expect(alertCard.locator('.alert-route')).toContainText('CDG → LIS');
    await expect(alertCard.locator('.read-badge')).toHaveText('Non lue');
    await expect(alertCard.locator('.observed-price')).toContainText(/€/);
    await expect(alertCard.locator('.target-price')).toContainText(/250,00\s*€/);
    await expect(page.locator('.nav-badge')).toHaveText('1');

    await alertCard.getByRole('button', { name: 'Marquer comme lue' }).click();
    await expect(alertCard.locator('.read-badge')).toHaveText('Lue');
    await expect(page.locator('.nav-badge')).toHaveCount(0);
    await expect(page.locator('.unread-pill')).toContainText('0 non lue(s)');
  });
});
