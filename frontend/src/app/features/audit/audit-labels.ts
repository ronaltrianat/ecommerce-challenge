const ACTIONS: Readonly<Record<string, string>> = {
  LOGIN_SUCCEEDED: 'Inicio de sesión',
  LOGIN_FAILED: 'Inicio de sesión fallido',
  USER_REGISTERED: 'Usuario registrado',
  USER_CREATED: 'Usuario creado',
  USER_UPDATED: 'Usuario actualizado',
  USER_STATUS_CHANGED: 'Estado de usuario cambiado',
  PASSWORD_CHANGED: 'Contraseña cambiada',
  PRODUCT_CREATED: 'Producto creado',
  PRODUCT_UPDATED: 'Producto actualizado',
  PRODUCT_ACTIVATED: 'Producto activado',
  PRODUCT_DEACTIVATED: 'Producto desactivado',
  CATEGORY_CREATED: 'Categoría creada',
  STOCK_ADJUSTED: 'Stock ajustado',
  ORDER_PLACED: 'Pedido realizado',
  ORDER_CANCELLED: 'Pedido cancelado',
  PROMOTION_CREATED: 'Promoción creada',
  PROMOTION_UPDATED: 'Promoción actualizada',
};

export const AUDIT_ACTIONS: readonly { code: string; label: string }[] = Object.entries(
  ACTIONS,
).map(([code, label]) => ({ code, label }));

export const AUDIT_ENTITY_TYPES: readonly string[] = [
  'User',
  'Product',
  'Category',
  'Inventory',
  'Order',
  'Promotion',
];

export function auditActionLabel(code: string): string {
  return ACTIONS[code] ?? code;
}
