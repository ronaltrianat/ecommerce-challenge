import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { host, type } from '../../../testing/dom';
import { sessionToken } from '../../../testing/jwt';
import { TOKEN_STORAGE_KEY } from '../../core/config/app.constants';
import { BasketStore } from '../orders/basket.store';
import { ProductListComponent } from './product-list.component';

const PAGE = {
  content: [
    {
      id: 1,
      sku: 'LAMP-1',
      name: 'Lámpara',
      description: null,
      categoryId: 1,
      categoryName: 'Hogar',
      price: 25,
      active: true,
      version: 0,
      createdAt: '',
      updatedAt: '',
    },
  ],
  page: 0,
  size: 10,
  totalElements: 1,
  totalPages: 1,
};

describe('ProductListComponent', () => {
  async function setup(role: 'ADMIN' | 'CUSTOMER') {
    sessionStorage.clear();
    sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken([role]));
    TestBed.configureTestingModule({
      imports: [ProductListComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ProductListComponent);
    fixture.detectChanges();
    // Requests are issued from effects; let them run before answering (whenStable would wait for the answers).
    await new Promise((resolve) => setTimeout(resolve));
    http.expectOne('/api/v1/categories').flush([{ id: 1, name: 'Hogar' }]);
    http
      .expectOne('/api/v1/promotions/active')
      .flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne((r) => r.url === '/api/v1/products').flush(PAGE);
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: host(fixture), http };
  }

  it('lets customers add products to their order', async () => {
    const { root } = await setup('CUSTOMER');
    expect(root.textContent).toContain('Lámpara');
    expect(root.textContent).toContain('$ 25,00');
    expect(root.querySelector('[aria-label="Editar Lámpara"]')).toBeNull();
    root.querySelector<HTMLButtonElement>('[aria-label="Agregar Lámpara al pedido"]')!.click();
    expect(TestBed.inject(BasketStore).itemCount()).toBe(1);
  });

  it('gives admins edit and activation controls and the status filter', async () => {
    const { root } = await setup('ADMIN');
    expect(root.querySelector('[aria-label="Editar Lámpara"]')).not.toBeNull();
    expect(root.querySelector('[aria-label="Desactivar Lámpara"]')).not.toBeNull();
    expect(root.textContent).toContain('Nuevo producto');
    expect(root.querySelector('[aria-label="Agregar Lámpara al pedido"]')).toBeNull();
  });

  it('searches after the user stops typing and starts again from page 0', async () => {
    const { root, http } = await setup('CUSTOMER');
    type(root.querySelector<HTMLInputElement>('input[type=search]')!, 'lamp');
    await new Promise((resolve) => setTimeout(resolve, 400));
    const request = http.expectOne((r) => r.url === '/api/v1/products');
    expect(request.request.params.get('q')).toBe('lamp');
    expect(request.request.params.get('page')).toBe('0');
    request.flush(PAGE);
  });

  it('shows the empty state and an error with retry', async () => {
    const { fixture, root, http } = await setup('CUSTOMER');
    type(root.querySelector<HTMLInputElement>('input[type=search]')!, 'zzz');
    await new Promise((resolve) => setTimeout(resolve, 400));
    http
      .expectOne((r) => r.url === '/api/v1/products')
      .flush({ ...PAGE, content: [], totalElements: 0 });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.textContent).toContain('No hay productos para mostrar');

    type(root.querySelector<HTMLInputElement>('input[type=search]')!, 'boom');
    await new Promise((resolve) => setTimeout(resolve, 400));
    http
      .expectOne((r) => r.url === '/api/v1/products')
      .flush({ code: 'internal_error', detail: 'x' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.textContent).toContain('No se pudo cargar la información');
    expect(root.textContent).toContain('Reintentar');
  });
});
