import type { Role } from '../auth/jwt';

export interface NavItem {
  readonly label: string;
  readonly icon: string;
  readonly path: string;
  /** Roles allowed to see the entry; empty means every authenticated user. */
  readonly roles: readonly Role[];
}

export const NAV_ITEMS: readonly NavItem[] = [
  { label: 'Productos', icon: 'storefront', path: '/productos', roles: [] },
  { label: 'Mis pedidos', icon: 'receipt_long', path: '/pedidos', roles: ['CUSTOMER'] },
  { label: 'Pedidos', icon: 'receipt_long', path: '/pedidos', roles: ['ADMIN'] },
  { label: 'Pedido aleatorio', icon: 'casino', path: '/pedidos/aleatorio', roles: [] },
  { label: 'Inventario', icon: 'inventory_2', path: '/inventario', roles: ['ADMIN'] },
  { label: 'Reportes', icon: 'bar_chart', path: '/reportes', roles: ['ADMIN'] },
  { label: 'Usuarios', icon: 'group', path: '/usuarios', roles: ['ADMIN'] },
  { label: 'Auditoría', icon: 'fact_check', path: '/auditoria', roles: ['ADMIN'] },
  { label: 'Promociones', icon: 'sell', path: '/promociones', roles: ['ADMIN'] },
];

/** Entries a user with the given roles may see. */
export function navItemsFor(roles: readonly Role[]): readonly NavItem[] {
  return NAV_ITEMS.filter(
    (item) => item.roles.length === 0 || item.roles.some((role) => roles.includes(role)),
  );
}
