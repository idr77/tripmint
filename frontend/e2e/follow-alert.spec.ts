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
    await page.locator('.account-trigger').click();
    await expect(page.getByRole('menuitem', { name: 'Déconnexion' })).toBeVisible();
    await page.locator('.account-trigger').click();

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

    // 4. Le favori apparaît sur /saved-searches (via menu Mon compte).
    const mainNav = page.getByRole('navigation', { name: 'Navigation principale' });
    await mainNav.locator('.account-trigger').click();
    await mainNav.getByRole('menuitem', { name: 'Mes favoris' }).click();
    await expect(page).toHaveURL(/\/saved-searches$/);
    const savedCard = page.locator('.saved-card').filter({ hasText: favoriteLabel });
    await expect(savedCard).toBeVisible();
    await expect(savedCard).toContainText('Paris-CDG (CDG) → Lisbonne (LIS)');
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
    await expect(alertCard.locator('.alert-route')).toContainText(
      'Paris-CDG (CDG) → Lisbonne (LIS)',
    );
    await expect(alertCard.locator('.read-badge')).toHaveText('Non lue');
    await expect(alertCard.locator('.observed-price')).toContainText(/€/);
    await expect(alertCard.locator('.target-price')).toContainText(/250,00\s*€/);
    await expect(page.locator('.nav-badge')).toHaveText('1');

    await alertCard.getByRole('button', { name: 'Marquer comme lue' }).click();
    await expect(alertCard.locator('.read-badge')).toHaveText('Lue');
    await expect(page.locator('.nav-badge')).toHaveCount(0);
    await expect(page.locator('.unread-pill')).toContainText('0 non lue(s)');
  });

  test('parcours anonyme : Suivre ce trajet → login → Créer un compte → retour recherche pré-remplie', async ({
    page,
  }) => {
    test.setTimeout(120_000);

    const uniqueSuffix = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const email = `e2e-anon-${uniqueSuffix}@tripmint.dev`;
    const displayName = 'E2E Anonyme';
    const departureDate = isoDateInDays(14);
    const returnDate = isoDateInDays(19);

    // 1. Recherche anonyme puis clic sur « Suivre ce trajet ».
    await page.goto('/search');
    await page.locator('#origin').fill('CDG');
    await page.locator('#destination').fill('LIS');
    await page.locator('#departureDate').fill(departureDate);
    await page.locator('#returnDate').fill(returnDate);
    await page.locator('#maxBudget').fill('260');
    await page.getByRole('button', { name: 'Rechercher des vols' }).click();
    await expect(page.getByRole('region', { name: 'Résultats de recherche' })).toBeVisible();

    await page.getByRole('button', { name: /Suivre ce trajet/ }).click();
    await expect(page).toHaveURL(/\/login\?returnUrl=/);
    const returnUrl = new URL(page.url()).searchParams.get('returnUrl') ?? '';
    expect(returnUrl).toContain('mode=fixed');
    expect(returnUrl).toContain('origin=CDG');
    expect(returnUrl).toContain('destination=LIS');
    expect(returnUrl).toContain(`departureDate=${departureDate}`);
    expect(returnUrl).toContain(`returnDate=${returnDate}`);
    expect(returnUrl).toContain('maxBudget=260');

    // 2. Le lien « Créer un compte » conserve le returnUrl jusqu'à l'inscription.
    await page.getByRole('link', { name: 'Créer un compte' }).click();
    await expect(page).toHaveURL(/\/register\?returnUrl=/);
    expect(new URL(page.url()).searchParams.get('returnUrl')).toBe(returnUrl);

    await page.locator('#register-display-name').fill(displayName);
    await page.locator('#register-email').fill(email);
    await page.locator('#register-password').fill(PASSWORD);
    await page.getByRole('button', { name: "S'inscrire" }).click();

    // 3. Retour automatique sur la recherche pré-remplie (budget inclus).
    await expect(page).toHaveURL(/\/search\?mode=fixed/);
    await expect(page.locator('.nav-user')).toHaveText(displayName);
    await expect(page.locator('#origin')).toHaveValue('Paris-CDG (CDG)');
    await expect(page.locator('#destination')).toHaveValue('Lisbonne (LIS)');
    await expect(page.locator('#departureDate')).toHaveValue(departureDate);
    await expect(page.locator('#returnDate')).toHaveValue(returnDate);
    await expect(page.locator('#maxBudget')).toHaveValue('260');

    // 4. La déconnexion redirige vers / et révoque l'accès aux pages protégées.
    await page.locator('.account-trigger').click();
    await page.getByRole('menuitem', { name: 'Déconnexion' }).click();
    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByRole('link', { name: 'Connexion' })).toBeVisible();

    await page.goto('/alerts');
    await expect(page).toHaveURL(/\/login\?returnUrl=%2Falerts/);
  });
});
