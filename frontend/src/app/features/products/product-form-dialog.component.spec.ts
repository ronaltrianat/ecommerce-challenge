import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import type { ProductResponse } from '../../api/generated/models';
import { buttonByText, host, type } from '../../../testing/dom';
import { NotificationService } from '../../core/notifications/notification.service';
import { ProductFormDialogComponent, type ProductFormData } from './product-form-dialog.component';

const PRODUCT: ProductResponse = {
  id: 5,
  sku: 'LAMP-1',
  name: 'Lámpara',
  description: null,
  categoryId: null,
  categoryName: null,
  price: 25,
  active: true,
  version: 3,
  createdAt: '2026-12-01T00:00:00Z',
  updatedAt: '2026-12-01T00:00:00Z',
};

describe('ProductFormDialogComponent', () => {
  function setup(data: ProductFormData) {
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [ProductFormDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: MAT_DIALOG_DATA, useValue: data },
        {
          provide: NotificationService,
          useValue: { success: vi.fn(), info: vi.fn(), error: vi.fn() },
        },
      ],
    });
    const fixture = TestBed.createComponent(ProductFormDialogComponent);
    fixture.detectChanges();
    const root = host(fixture);
    const submit = async () => {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
      fixture.detectChanges();
    };
    return { fixture, root, submit, dialogRef, http: TestBed.inject(HttpTestingController) };
  }

  it('validates price decimals and required fields before calling the API', async () => {
    const { root, submit, http } = setup({ categories: [] });
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=sku]')!, 'NEW-1');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=name]')!, 'Nuevo');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=price]')!, '10.999');
    await submit();
    expect(root.textContent).toContain('Usa máximo 2 decimales.');
    http.expectNone('/api/v1/products');
  });

  it('creates a product', async () => {
    const { root, submit, dialogRef, http } = setup({ categories: [] });
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=sku]')!, 'NEW-1');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=name]')!, 'Nuevo');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=price]')!, '19.90');
    await submit();
    const request = http.expectOne('/api/v1/products');
    expect(request.request.body).toMatchObject({
      sku: 'NEW-1',
      name: 'Nuevo',
      price: 19.9,
      active: true,
      initialStock: 0,
    });
    request.flush({ ...PRODUCT, id: 6 }, { status: 201, statusText: 'Created' });
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('edits with the version it read and recovers from a concurrent modification', async () => {
    const { root, submit, fixture, dialogRef, http } = setup({ product: PRODUCT, categories: [] });
    await submit();
    const first = http.expectOne('/api/v1/products/5');
    expect(first.request.method).toBe('PUT');
    expect(first.request.body.version).toBe(3);
    first.flush(
      { code: 'concurrent_modification', detail: 'x' },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    // The user is told to reload and gets a button for it.
    expect(root.querySelector('[role=alert]')?.textContent).toContain('Recarga');
    buttonByText(root, 'Recargar').click();
    http.expectOne('/api/v1/products/5').flush({ ...PRODUCT, name: 'Lámpara v2', version: 4 });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelector<HTMLInputElement>('input[formcontrolname=name]')!.value).toBe(
      'Lámpara v2',
    );
    expect(root.querySelector('[role=alert]')).toBeNull();

    await submit();
    const second = http.expectOne('/api/v1/products/5');
    expect(second.request.body.version).toBe(4);
    second.flush({ ...PRODUCT, version: 5 });
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('shows a taken SKU next to the field', async () => {
    const { root, submit, fixture, http } = setup({ categories: [] });
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=sku]')!, 'DUP');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=name]')!, 'x');
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=price]')!, '1');
    await submit();
    http
      .expectOne('/api/v1/products')
      .flush({ code: 'sku_taken', detail: 'x' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.textContent).toContain('Ya existe un producto con ese SKU.');
  });
});
