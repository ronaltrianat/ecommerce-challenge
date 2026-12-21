import { expect, type Page } from '@playwright/test';

export const PASSWORD = 'Demo-Password-1';

export const USERS = {
  admin: 'admin@demo.local',
  /** Frequent customer: 6 orders in the last 70 days. */
  ana: 'ana@demo.local',
  /** New customer. */
  luis: 'luis@demo.local',
} as const;

/** Signs in through the login form and waits for the catalog (the default screen). */
export async function login(page: Page, email: string): Promise<void> {
  await page.goto('/login');
  await submitLogin(page, email);
}

/** Fills in the login form that is already on screen, without reloading the application. */
export async function submitLogin(page: Page, email: string): Promise<void> {
  await page.getByLabel('Correo electrónico').fill(email);
  await page.getByLabel('Contraseña').fill(PASSWORD);
  await page.getByRole('button', { name: 'Iniciar sesión' }).click();
  await expect(page).toHaveURL(/\/productos$/);
}

/** The order's totals block as `label -> value`. */
export async function readBreakdown(page: Page): Promise<Record<string, string>> {
  const labels = await page.locator('.breakdown dt').allTextContents();
  const values = await page.locator('.breakdown dd').allTextContents();
  return Object.fromEntries(labels.map((label, index) => [label.trim(), values[index].trim()]));
}
