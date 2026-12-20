import { HttpErrorResponse } from '@angular/common/http';

/** One validation failure reported by the server (RFC 9457 extension member `errors`). */
export interface FieldError {
  readonly field: string;
  readonly message: string;
}

/** Normalised view of an RFC 9457 ProblemDetail (or of a failure that never reached the server). */
export interface ApiProblem {
  readonly status: number;
  readonly code: string;
  readonly detail: string;
  readonly requestId?: string;
  readonly fieldErrors: readonly FieldError[];
}

/** Error thrown by the error interceptor so callers can switch on `problem.code`. */
export class ApiError extends Error {
  constructor(readonly problem: ApiProblem) {
    super(problem.detail);
    this.name = 'ApiError';
  }
}

const MESSAGES_BY_CODE: Readonly<Record<string, string>> = {
  network_error: 'No se pudo contactar con el servidor. Revisa tu conexión e inténtalo de nuevo.',
  unauthorized: 'Tu sesión no es válida o ha expirado. Inicia sesión de nuevo.',
  forbidden: 'No tienes permiso para realizar esta acción.',
  validation_failed: 'Hay datos inválidos. Revisa los campos marcados.',
  insufficient_stock: 'No hay stock suficiente para completar la operación.',
  sku_taken: 'Ya existe un producto con ese SKU.',
  email_taken: 'Ya existe una cuenta con ese correo.',
  promotion_overlap: 'Otra promoción activa se cruza con ese rango de fechas.',
  invalid_window: 'La fecha de fin debe ser posterior a la de inicio.',
  discount_over_100: 'La suma de descuentos no puede superar el 100%.',
  concurrent_modification:
    'Otra persona modificó este registro mientras lo editabas. Recarga para ver la versión actual.',
  idempotency_key_reused:
    'Esta solicitud ya se usó con un contenido distinto. Revisa el pedido e inténtalo de nuevo.',
  product_unavailable: 'Alguno de los productos ya no está disponible.',
  no_products_available: 'No hay productos con stock para armar un pedido aleatorio.',
  order_not_cancellable: 'Solo se pueden cancelar los pedidos en estado "Realizado".',
  invalid_sort: 'No se puede ordenar por esa columna.',
  cannot_disable_self: 'No puedes deshabilitar tu propia cuenta.',
  cannot_change_own_role: 'No puedes cambiar tu propio rol.',
  wrong_password: 'La contraseña actual no es correcta.',
  password_too_long: 'La contraseña es demasiado larga (máximo 72 bytes).',
  zero_adjustment: 'El ajuste no puede ser cero.',
  category_exists: 'Ya existe una categoría con ese nombre.',
  category_not_found: 'La categoría seleccionada no existe.',
  product_not_found: 'El producto no existe.',
  order_not_found: 'El pedido no existe.',
  user_not_found: 'El usuario no existe.',
  promotion_not_found: 'La promoción no existe.',
  data_conflict: 'La operación entra en conflicto con datos existentes.',
  internal_error: 'Ocurrió un error inesperado en el servidor. Inténtalo de nuevo más tarde.',
};

const MESSAGES_BY_STATUS: Readonly<Record<number, string>> = {
  400: 'La solicitud no es válida.',
  401: MESSAGES_BY_CODE['unauthorized'],
  403: MESSAGES_BY_CODE['forbidden'],
  404: 'No se encontró el recurso solicitado.',
  409: 'La operación entra en conflicto con el estado actual.',
  429: 'Demasiadas solicitudes. Espera un momento e inténtalo de nuevo.',
  500: MESSAGES_BY_CODE['internal_error'],
  502: 'El servidor no está disponible en este momento.',
  503: 'El servidor no está disponible en este momento.',
  504: 'El servidor tardó demasiado en responder.',
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function parseFieldErrors(value: unknown): FieldError[] {
  if (!Array.isArray(value)) {
    return [];
  }
  return value.flatMap((entry: unknown) =>
    isRecord(entry) && typeof entry['field'] === 'string' && typeof entry['message'] === 'string'
      ? [{ field: entry['field'], message: entry['message'] }]
      : [],
  );
}

/** Converts whatever an HTTP call rejected with into an {@link ApiProblem}. Never throws. */
export function toApiProblem(error: unknown): ApiProblem {
  if (error instanceof ApiError) {
    return error.problem;
  }
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return {
        status: 0,
        code: 'network_error',
        detail: MESSAGES_BY_CODE['network_error'],
        fieldErrors: [],
      };
    }
    const body: unknown = error.error;
    if (isRecord(body)) {
      return {
        status: error.status,
        code: typeof body['code'] === 'string' ? body['code'] : `http_${error.status}`,
        detail:
          typeof body['detail'] === 'string'
            ? body['detail']
            : (MESSAGES_BY_STATUS[error.status] ?? error.message),
        requestId: typeof body['requestId'] === 'string' ? body['requestId'] : undefined,
        fieldErrors: parseFieldErrors(body['errors']),
      };
    }
    return {
      status: error.status,
      code: `http_${error.status}`,
      detail: MESSAGES_BY_STATUS[error.status] ?? error.message,
      fieldErrors: [],
    };
  }
  return {
    status: -1,
    code: 'unknown_error',
    detail: error instanceof Error ? error.message : 'Ocurrió un error inesperado.',
    fieldErrors: [],
  };
}

/**
 * Text to show the user: a friendly Spanish message for known codes, otherwise the server's `detail`
 * (which is English), otherwise a generic message by HTTP status.
 */
export function problemMessage(problem: ApiProblem): string {
  const byCode = MESSAGES_BY_CODE[problem.code];
  if (byCode) {
    return byCode;
  }
  return problem.detail || MESSAGES_BY_STATUS[problem.status] || 'Ocurrió un error inesperado.';
}

export function isConcurrentModification(error: unknown): boolean {
  return toApiProblem(error).code === 'concurrent_modification';
}

/** Message for an unknown `error` value coming out of a resource or a failed request; null when there is none. */
export function errorText(error: unknown): string | null {
  return error ? problemMessage(toApiProblem(error)) : null;
}
