import { expect, test } from '@playwright/test';
import { login, readBreakdown, USERS } from './support';

test('customer places a standard order and sees the discount breakdown', async ({ page }) => {
  await login(page, USERS.ana);

  // Promotion banner of the shop.
  await expect(page.getByText(/Promoción vigente: 10%/)).toBeVisible();

  const row = page.getByRole('row').filter({ hasText: 'MOU-001' });
  await row.getByRole('button', { name: /Agregar/ }).click();
  await page.getByRole('link', { name: 'Ver mi pedido' }).click();
  await expect(page).toHaveURL(/\/pedidos\/nuevo$/);

  // Live quote before confirming: ana is a frequent customer, so base + bonus.
  await expect(page.locator('.breakdown')).toContainText('Cliente frecuente (5%)');

  await page.getByRole('button', { name: 'Confirmar pedido' }).click();
  await expect(page).toHaveURL(/\/pedidos\/\d+$/);
  await expect(page.getByRole('heading', { name: /^Pedido #\d+$/ })).toBeVisible();

  const breakdown = await readBreakdown(page);
  expect(breakdown['Promoción vigente (10%)']).toBeTruthy();
  expect(breakdown['Cliente frecuente (5%)']).toBeTruthy();
  expect(breakdown['Subtotal']).toContain('24,50');
  expect(breakdown['Total']).toBeTruthy();
  await expect(page.getByRole('table', { name: 'Productos del pedido' })).toContainText(
    'Mouse inalámbrico',
  );
});

test('customer places a random order', async ({ page }) => {
  await login(page, USERS.luis);
  await page.getByRole('link', { name: 'Pedido aleatorio' }).first().click();
  await expect(page).toHaveURL(/\/pedidos\/aleatorio$/);

  await page.getByRole('radio', { name: '2' }).click();
  await page.getByRole('button', { name: 'Generar pedido aleatorio' }).click();

  await expect(page).toHaveURL(/\/pedidos\/\d+$/);
  // 50% replaces the 10% base discount; luis is not a frequent customer.
  await expect(page.locator('.breakdown')).toContainText('Pedido aleatorio (50%)');
  await expect(page.locator('.breakdown')).not.toContainText('Promoción vigente (10%)');
  await expect(page.getByText('Aleatorio', { exact: true })).toBeVisible();
});
