import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { sessionToken } from '../../../testing/jwt';
import { ApiError } from '../../shared/util/problem-details';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';
import { NotificationService } from '../notifications/notification.service';
import { authInterceptor } from './auth.interceptor';
import { errorInterceptor } from './error.interceptor';
import { localErrors } from './http-context';

describe('HTTP interceptors', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  const notifier = { error: vi.fn(), success: vi.fn(), info: vi.fn() };
  let navigate: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    sessionStorage.clear();
    notifier.error.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: NotificationService, useValue: notifier },
      ],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  describe('authInterceptor', () => {
    it('adds the bearer token to API calls', () => {
      const token = sessionToken(['CUSTOMER']);
      sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
      http.get('/api/v1/products').subscribe();
      expect(controller.expectOne('/api/v1/products').request.headers.get('Authorization')).toBe(
        `Bearer ${token}`,
      );
    });

    it('does not send credentials to the public auth endpoints or to other hosts', () => {
      sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['CUSTOMER']));
      http.post('/api/v1/auth/login', {}).subscribe();
      http.get('https://elsewhere.example/data').subscribe();
      expect(controller.expectOne('/api/v1/auth/login').request.headers.has('Authorization')).toBe(
        false,
      );
      expect(
        controller.expectOne('https://elsewhere.example/data').request.headers.has('Authorization'),
      ).toBe(false);
    });

    it('sends nothing when anonymous', () => {
      http.get('/api/v1/products').subscribe();
      expect(controller.expectOne('/api/v1/products').request.headers.has('Authorization')).toBe(
        false,
      );
    });
  });

  describe('errorInterceptor', () => {
    it('logs out and redirects to login on 401', () => {
      sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['CUSTOMER']));
      http.get('/api/v1/orders').subscribe({ error: () => undefined });
      controller
        .expectOne('/api/v1/orders')
        .flush({ code: 'unauthorized', detail: 'x' }, { status: 401, statusText: 'Unauthorized' });
      expect(sessionStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
      expect(navigate).toHaveBeenCalledWith(['/login'], expect.anything());
    });

    it('does not treat a failed login as an expired session', () => {
      http
        .post('/api/v1/auth/login', {}, { context: localErrors() })
        .subscribe({ error: () => undefined });
      controller
        .expectOne('/api/v1/auth/login')
        .flush({ code: 'unauthorized', detail: 'x' }, { status: 401, statusText: 'Unauthorized' });
      expect(navigate).not.toHaveBeenCalled();
    });

    it('rethrows an ApiError and notifies writes in Spanish', () => {
      let caught: unknown;
      http.post('/api/v1/orders', {}).subscribe({ error: (e: unknown) => (caught = e) });
      controller
        .expectOne('/api/v1/orders')
        .flush(
          { code: 'insufficient_stock', detail: 'Not enough stock for product 4.' },
          { status: 409, statusText: 'Conflict' },
        );
      expect(caught).toBeInstanceOf(ApiError);
      expect((caught as ApiError).problem.code).toBe('insufficient_stock');
      expect(notifier.error).toHaveBeenCalledWith(
        'No hay stock suficiente para completar la operación.',
      );
    });

    it('stays silent for reads (the screen renders its own error state)', () => {
      http.get('/api/v1/products').subscribe({ error: () => undefined });
      controller
        .expectOne('/api/v1/products')
        .flush(
          { code: 'internal_error', detail: 'x' },
          { status: 500, statusText: 'Server Error' },
        );
      expect(notifier.error).not.toHaveBeenCalled();
    });

    it('stays silent when the caller handles errors itself', () => {
      http
        .put('/api/v1/products/1', {}, { context: localErrors() })
        .subscribe({ error: () => undefined });
      controller
        .expectOne('/api/v1/products/1')
        .flush(
          { code: 'concurrent_modification', detail: 'x' },
          { status: 409, statusText: 'Conflict' },
        );
      expect(notifier.error).not.toHaveBeenCalled();
    });

    it('reports a network failure', () => {
      let caught: unknown;
      http.post('/api/v1/orders', {}).subscribe({ error: (e: unknown) => (caught = e) });
      controller.expectOne('/api/v1/orders').error(new ProgressEvent('error'));
      expect((caught as ApiError).problem.code).toBe('network_error');
      expect(notifier.error).toHaveBeenCalled();
      expect(caught).not.toBeInstanceOf(HttpErrorResponse);
    });
  });
});
