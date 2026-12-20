const REASONS: Readonly<Record<string, string>> = {
  INITIAL: 'Stock inicial',
  ORDER: 'Pedido',
  CANCEL: 'Cancelación de pedido',
  ADJUSTMENT: 'Ajuste manual',
};

export function movementReasonLabel(reason: string): string {
  return REASONS[reason] ?? reason;
}

/** Stock at or below the threshold is flagged as low. */
export function isLowStock(quantity: number, threshold: number): boolean {
  return quantity <= threshold;
}
