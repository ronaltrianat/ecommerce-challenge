import { navItemsFor } from './nav-items';

describe('navItemsFor', () => {
  it('shows customers shopping entries only', () => {
    expect(navItemsFor(['CUSTOMER']).map((item) => item.label)).toEqual([
      'Productos',
      'Mis pedidos',
      'Pedido aleatorio',
    ]);
  });

  it('adds the back-office entries for admins', () => {
    const labels = navItemsFor(['ADMIN']).map((item) => item.label);
    expect(labels).toEqual([
      'Productos',
      'Pedidos',
      'Pedido aleatorio',
      'Inventario',
      'Reportes',
      'Usuarios',
      'Auditoría',
      'Promociones',
    ]);
  });

  it('shows nothing role-specific without roles', () => {
    expect(navItemsFor([]).map((item) => item.label)).toEqual(['Productos', 'Pedido aleatorio']);
  });
});
