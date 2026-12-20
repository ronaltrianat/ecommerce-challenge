import type { Routes } from '@angular/router';

export const ORDER_ROUTES: Routes = [
  {
    path: '',
    title: 'Pedidos',
    loadComponent: () => import('./order-list.component').then((m) => m.OrderListComponent),
  },
  {
    path: 'nuevo',
    title: 'Nuevo pedido',
    loadComponent: () => import('./order-create.component').then((m) => m.OrderCreateComponent),
  },
  {
    path: 'aleatorio',
    title: 'Pedido aleatorio',
    loadComponent: () => import('./order-random.component').then((m) => m.OrderRandomComponent),
  },
  {
    path: ':id',
    title: 'Detalle del pedido',
    loadComponent: () => import('./order-detail.component').then((m) => m.OrderDetailComponent),
  },
];
