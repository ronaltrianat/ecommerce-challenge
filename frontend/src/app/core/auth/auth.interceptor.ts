import type { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

const PUBLIC_ENDPOINTS = ['/api/v1/auth/login', '/api/v1/auth/register'];

/** Adds `Authorization: Bearer <token>` to API calls (never to the public auth endpoints). */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(AuthService).accessToken();
  const isApiCall = request.url.startsWith('/api/');
  if (!token || !isApiCall || PUBLIC_ENDPOINTS.includes(request.url)) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
