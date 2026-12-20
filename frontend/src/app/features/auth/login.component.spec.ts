import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { buttonByText, host, type } from '../../../testing/dom';
import { sessionToken } from '../../../testing/jwt';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  function setup() {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const navigateByUrl = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    const root = host(fixture);
    const fill = (email: string, password: string) => {
      type(root.querySelector<HTMLInputElement>('input[type=email]')!, email);
      type(root.querySelector<HTMLInputElement>('input[type=password]')!, password);
    };
    const submit = async () => {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    return {
      fixture,
      root,
      fill,
      submit,
      navigateByUrl,
      http: TestBed.inject(HttpTestingController),
    };
  }

  it('shows validation messages instead of calling the API', async () => {
    const { fixture, root, submit, http } = setup();
    await submit();
    fixture.detectChanges();
    expect(root.textContent).toContain('Este campo es obligatorio.');
    http.expectNone('/api/v1/auth/login');
  });

  it('logs in and goes to the requested page', async () => {
    const { fixture, fill, submit, navigateByUrl, http } = setup();
    fixture.componentRef.setInput('returnUrl', '/pedidos');
    fill('ana@demo.local', 'Demo-Password-1');
    await submit();

    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.body).toEqual({ email: 'ana@demo.local', password: 'Demo-Password-1' });
    request.flush({
      accessToken: sessionToken(['CUSTOMER']),
      tokenType: 'Bearer',
      expiresIn: 3600,
    });
    await fixture.whenStable();

    expect(navigateByUrl).toHaveBeenCalledWith('/pedidos');
  });

  it('refuses an external returnUrl', async () => {
    const { fixture, fill, submit, navigateByUrl, http } = setup();
    fixture.componentRef.setInput('returnUrl', 'https://evil.example');
    fill('ana@demo.local', 'x');
    await submit();
    http
      .expectOne('/api/v1/auth/login')
      .flush({ accessToken: sessionToken(['CUSTOMER']), tokenType: 'Bearer', expiresIn: 3600 });
    await fixture.whenStable();
    expect(navigateByUrl).toHaveBeenCalledWith('/');
  });

  it('explains wrong credentials and keeps the form usable', async () => {
    const { fixture, root, fill, submit, http } = setup();
    fill('ana@demo.local', 'wrong');
    await submit();
    http
      .expectOne('/api/v1/auth/login')
      .flush({ code: 'unauthorized', detail: 'x' }, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('[role=alert]')?.textContent).toContain(
      'Correo o contraseña incorrectos.',
    );
    expect(buttonByText(root, 'Iniciar sesión').disabled).toBe(false);
  });

  it('disables the button while the request is in flight (no double submit)', async () => {
    const { fixture, root, fill, submit, http } = setup();
    fill('ana@demo.local', 'x');
    await submit();
    fixture.detectChanges();
    expect(root.querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);
    http
      .expectOne('/api/v1/auth/login')
      .flush({ accessToken: sessionToken(['CUSTOMER']), tokenType: 'Bearer', expiresIn: 3600 });
  });
});
