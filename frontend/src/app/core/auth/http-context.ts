import { HttpContext, HttpContextToken } from '@angular/common/http';

/** Set on requests whose caller handles failures itself (forms, concurrency prompts): no automatic snackbar. */
export const HANDLES_ERRORS_LOCALLY = new HttpContextToken<boolean>(() => false);

/** Request context for calls that report their own errors. */
export function localErrors(): HttpContext {
  return new HttpContext().set(HANDLES_ERRORS_LOCALLY, true);
}
