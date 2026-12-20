import { HttpErrorResponse, type HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { ApiError, problemMessage, toApiProblem } from '../../shared/util/problem-details';
import { NotificationService } from '../notifications/notification.service';
import { AuthService } from './auth.service';
import { HANDLES_ERRORS_LOCALLY } from './http-context';

const LOGIN_URL = '/api/v1/auth/login';

/**
 * Turns every HTTP failure into an {@link ApiError} (so callers can switch on `problem.code`), logs the user
 * out on 401 and shows the message in a snackbar. Reads (GET) are not notified because the screen that
 * issued them renders its own error state; writes can opt out with {@link HANDLES_ERRORS_LOCALLY}.
 */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const notifier = inject(NotificationService);

  return next(request).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        return throwError(() => error);
      }
      const problem = toApiProblem(error);
      const sessionLost = error.status === 401 && request.url !== LOGIN_URL;
      if (sessionLost) {
        if (!router.url.startsWith('/login')) {
          auth.logout({ expired: true, returnUrl: router.url });
        }
      } else if (request.method !== 'GET' && !request.context.get(HANDLES_ERRORS_LOCALLY)) {
        notifier.error(problemMessage(problem));
      }
      return throwError(() => new ApiError(problem));
    }),
  );
};
