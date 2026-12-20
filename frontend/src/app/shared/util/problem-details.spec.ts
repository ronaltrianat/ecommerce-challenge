import { HttpErrorResponse } from '@angular/common/http';
import {
  ApiError,
  errorText,
  isConcurrentModification,
  problemMessage,
  toApiProblem,
} from './problem-details';

function failure(status: number, body: unknown): HttpErrorResponse {
  return new HttpErrorResponse({ status, error: body });
}

describe('toApiProblem', () => {
  it('reads code, detail, requestId and field errors from a ProblemDetail', () => {
    const problem = toApiProblem(
      failure(400, {
        status: 400,
        code: 'validation_failed',
        detail: 'Validation failed.',
        requestId: 'req-1',
        errors: [{ field: 'sku', message: 'must not be blank' }, { nonsense: true }],
      }),
    );
    expect(problem).toEqual({
      status: 400,
      code: 'validation_failed',
      detail: 'Validation failed.',
      requestId: 'req-1',
      fieldErrors: [{ field: 'sku', message: 'must not be blank' }],
    });
  });

  it('maps a network failure (status 0) to network_error', () => {
    expect(toApiProblem(new HttpErrorResponse({ status: 0 })).code).toBe('network_error');
  });

  it('falls back to an http_<status> code when the body is not a ProblemDetail', () => {
    const problem = toApiProblem(failure(502, '<html>Bad gateway</html>'));
    expect(problem.code).toBe('http_502');
    expect(problem.detail).toContain('no está disponible');
  });

  it('unwraps an ApiError and tolerates arbitrary values', () => {
    const inner = toApiProblem(failure(409, { code: 'sku_taken', detail: 'x' }));
    expect(toApiProblem(new ApiError(inner))).toBe(inner);
    expect(toApiProblem(new Error('boom')).detail).toBe('boom');
    expect(toApiProblem(undefined).code).toBe('unknown_error');
  });
});

describe('problemMessage', () => {
  it('prefers the Spanish message for known codes over the English detail', () => {
    const problem = toApiProblem(
      failure(409, { code: 'insufficient_stock', detail: 'Not enough stock for product 4.' }),
    );
    expect(problemMessage(problem)).toBe('No hay stock suficiente para completar la operación.');
  });

  it('shows the server detail for unknown codes', () => {
    const problem = toApiProblem(
      failure(422, { code: 'brand_new_rule', detail: 'Something specific.' }),
    );
    expect(problemMessage(problem)).toBe('Something specific.');
  });

  it('covers the codes the UI switches on', () => {
    for (const code of [
      'insufficient_stock',
      'sku_taken',
      'promotion_overlap',
      'concurrent_modification',
      'idempotency_key_reused',
      'product_unavailable',
      'no_products_available',
      'invalid_sort',
      'email_taken',
    ]) {
      const message = problemMessage(toApiProblem(failure(409, { code, detail: 'english' })));
      expect(message, code).not.toBe('english');
    }
  });
});

describe('helpers', () => {
  it('detects concurrent modification', () => {
    expect(
      isConcurrentModification(failure(409, { code: 'concurrent_modification', detail: '' })),
    ).toBe(true);
    expect(isConcurrentModification(failure(409, { code: 'sku_taken', detail: '' }))).toBe(false);
  });

  it('errorText is null without an error', () => {
    expect(errorText(undefined)).toBeNull();
    expect(errorText(failure(403, { code: 'forbidden', detail: 'x' }))).toBe(
      'No tienes permiso para realizar esta acción.',
    );
  });
});
