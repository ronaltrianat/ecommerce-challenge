import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { host } from '../../../testing/dom';
import { sessionToken } from '../../../testing/jwt';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';
import { ShellComponent } from './shell.component';

describe('ShellComponent', () => {
  async function render(role: 'ADMIN' | 'CUSTOMER') {
    sessionStorage.clear();
    sessionStorage.setItem(
      TOKEN_STORAGE_KEY,
      sessionToken([role], 3600, `${role.toLowerCase()}@demo.local`),
    );
    TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    http
      .expectOne('/api/v1/auth/me')
      .flush({ id: 1, email: 'x', fullName: 'Persona Demo', role, status: 'ACTIVE' });
    await fixture.whenStable();
    fixture.detectChanges();
    return host(fixture);
  }

  const links = (root: HTMLElement) =>
    Array.from(root.querySelectorAll('nav a span')).map((a) => a.textContent?.trim());

  it('offers customers the shopping screens only', async () => {
    const root = await render('CUSTOMER');
    expect(links(root)).toEqual(['Productos', 'Mis pedidos', 'Pedido aleatorio']);
    expect(root.textContent).toContain('Persona Demo');
  });

  it('adds the back-office screens for admins', async () => {
    const root = await render('ADMIN');
    expect(links(root)).toEqual(
      expect.arrayContaining(['Inventario', 'Reportes', 'Usuarios', 'Auditoría', 'Promociones']),
    );
  });
});
