import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { ActivePromotionStore } from './active-promotion.store';
import { describePromotion } from './promotion-text';

/** Banner with the promotion terms currently in force (or the lack of one). */
@Component({
  selector: 'app-promotion-banner',
  imports: [MatIcon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (terms() !== undefined) {
      <div class="banner" [class.none]="!terms()" role="status">
        <mat-icon aria-hidden="true">{{ terms() ? 'local_offer' : 'info' }}</mat-icon>
        <span>{{ text() }}</span>
      </div>
    }
  `,
  styles: `
    .banner {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 10px 16px;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
    }
    .banner.none {
      background: var(--mat-sys-surface-container-high);
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class PromotionBannerComponent {
  private readonly store = inject(ActivePromotionStore);
  protected readonly terms = this.store.terms;
  protected readonly text = computed(() => describePromotion(this.terms()));

  constructor() {
    this.store.refresh();
  }
}
