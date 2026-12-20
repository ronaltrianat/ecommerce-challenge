import { inject } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';
import type { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth/auth.guard';
import { AuthService } from './core/auth/auth.service';
import { SpanishPaginatorIntl } from './core/i18n/spanish-paginator-intl';

/**
 * Everything behind the login, loaded as one lazy chunk so the login screen does not pay for the tables,
 * dialogs and paginator of the rest of the app.
 */
export const AUTHENTICATED_ROUTES: Routes = [
  {
    path: '',
    canActivate: [authGuard],
    providers: [{ provide: MatPaginatorIntl, useClass: SpanishPaginatorIntl }],
    loadComponent: () => import('./core/layout/shell.component').then((m) => m.ShellComponent),
    children: [
      {
        path: '',
        pathMatch: 'full',
        redirectTo: () => (inject(AuthService).isAuthenticated() ? '/productos' : '/login'),
      },
      {
        path: 'productos',
        loadChildren: () =>
          import('./features/products/products.routes').then((m) => m.PRODUCT_ROUTES),
      },
      {
        path: 'pedidos',
        loadChildren: () => import('./features/orders/orders.routes').then((m) => m.ORDER_ROUTES),
      },
      {
        path: 'inventario',
        canActivate: [roleGuard(['ADMIN'])],
        loadChildren: () =>
          import('./features/inventory/inventory.routes').then((m) => m.INVENTORY_ROUTES),
      },
      {
        path: 'reportes',
        canActivate: [roleGuard(['ADMIN'])],
        title: 'Reportes',
        loadComponent: () =>
          import('./features/reports/reports.component').then((m) => m.ReportsComponent),
      },
      {
        path: 'usuarios',
        canActivate: [roleGuard(['ADMIN'])],
        title: 'Usuarios',
        loadComponent: () =>
          import('./features/users/users.component').then((m) => m.UsersComponent),
      },
      {
        path: 'auditoria',
        canActivate: [roleGuard(['ADMIN'])],
        title: 'Auditoría',
        loadComponent: () =>
          import('./features/audit/audit.component').then((m) => m.AuditComponent),
      },
      {
        path: 'promociones',
        canActivate: [roleGuard(['ADMIN'])],
        title: 'Promociones',
        loadComponent: () =>
          import('./features/promotions/promotions.component').then((m) => m.PromotionsComponent),
      },
      {
        path: 'sin-permiso',
        title: 'Sin permiso',
        loadComponent: () =>
          import('./core/layout/forbidden.component').then((m) => m.ForbiddenComponent),
      },
      {
        path: '**',
        title: 'No encontrado',
        loadComponent: () =>
          import('./core/layout/not-found.component').then((m) => m.NotFoundComponent),
      },
    ],
  },
];
