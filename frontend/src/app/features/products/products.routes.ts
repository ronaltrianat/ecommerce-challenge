import type { Routes } from '@angular/router';

export const PRODUCT_ROUTES: Routes = [
  {
    path: '',
    title: 'Productos',
    loadComponent: () => import('./product-list.component').then((m) => m.ProductListComponent),
  },
  {
    path: ':id',
    title: 'Detalle del producto',
    loadComponent: () => import('./product-detail.component').then((m) => m.ProductDetailComponent),
  },
];
