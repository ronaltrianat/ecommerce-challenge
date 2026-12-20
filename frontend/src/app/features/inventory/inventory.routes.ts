import type { Routes } from '@angular/router';

export const INVENTORY_ROUTES: Routes = [
  {
    path: '',
    title: 'Inventario',
    loadComponent: () => import('./inventory.component').then((m) => m.InventoryComponent),
  },
  {
    path: ':productId/movimientos',
    title: 'Movimientos de inventario',
    loadComponent: () => import('./movements.component').then((m) => m.MovementsComponent),
  },
];
