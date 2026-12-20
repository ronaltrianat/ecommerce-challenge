import { expect, test } from '@playwright/test';
import { login, USERS } from './support';

test('admin creates a product and finds it in the catalog', async ({ page }) => {
  const sku = `E2E-${Date.now()}`;
  await login(page, USERS.admin);

  await page.getByRole('button', { name: 'Nuevo producto' }).click();
  const dialog = page.getByRole('dialog', { name: 'Nuevo producto' });
  await dialog.getByLabel('SKU').fill(sku);
  await dialog.getByLabel('Nombre').fill('Producto de prueba e2e');
  await dialog.getByLabel('Precio').fill('12.50');
  await dialog.getByLabel('Stock inicial').fill('5');
  await dialog.getByRole('button', { name: 'Guardar' }).click();

  await expect(page.getByText('Producto creado.')).toBeVisible();
  await expect(dialog).toBeHidden();

  await page.getByRole('searchbox', { name: /Buscar productos/ }).fill(sku);
  const row = page.getByRole('row').filter({ hasText: sku });
  await expect(row).toBeVisible();
  await expect(row).toContainText('Producto de prueba e2e');
  await expect(row).toContainText('12,50');
});
