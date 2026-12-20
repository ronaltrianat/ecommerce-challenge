import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

type Tone = 'ok' | 'warn' | 'bad' | 'neutral';

const LABELS: Readonly<Record<string, { label: string; tone: Tone }>> = {
  PLACED: { label: 'Realizado', tone: 'ok' },
  CANCELLED: { label: 'Cancelado', tone: 'bad' },
  STANDARD: { label: 'Estándar', tone: 'neutral' },
  RANDOM: { label: 'Aleatorio', tone: 'warn' },
  ACTIVE: { label: 'Activo', tone: 'ok' },
  DISABLED: { label: 'Deshabilitado', tone: 'bad' },
  ADMIN: { label: 'Administrador', tone: 'warn' },
  CUSTOMER: { label: 'Cliente', tone: 'neutral' },
};

/** Visual label for enum-like server values (order status/type, user status/role). */
@Component({
  selector: 'app-status-chip',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="chip" [class]="view().tone">{{ view().label }}</span>`,
})
export class StatusChipComponent {
  readonly value = input.required<string>();
  protected readonly view = computed(
    () => LABELS[this.value()] ?? { label: this.value(), tone: 'neutral' as Tone },
  );
}
