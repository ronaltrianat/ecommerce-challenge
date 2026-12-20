import { expect, test } from '@playwright/test';
import { login, USERS } from './support';

test('admin signs in and sees the product list', async ({ page }) => {
  await login(page, USERS.admin);

  await expect(page.getByRole('heading', { name: 'Catálogo de productos' })).toBeVisible();
  const table = page.getByRole('table', { name: 'Productos' });
  await expect(table).toBeVisible();
  await expect(table.getByRole('row')).not.toHaveCount(1); // header + at least one product
  // Admin-only navigation and controls.
  await expect(page.getByRole('link', { name: 'Usuarios' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Nuevo producto' })).toBeVisible();
});

test('anonymous visitors are sent to the login screen', async ({ page }) => {
  await page.goto('/pedidos');
  await expect(page).toHaveURL(/\/login\?returnUrl=%2Fpedidos/);
  await expect(page.getByRole('heading', { name: 'Iniciar sesión' })).toBeVisible();
});
