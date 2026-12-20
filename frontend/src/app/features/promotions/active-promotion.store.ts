import { inject, Injectable, signal } from '@angular/core';
import { PromotionsService } from '../../api/generated/endpoints';
import type { PromotionTerms } from '../../api/generated/models';

/**
 * Terms of the promotion in force. `undefined` while loading, `null` when there is none (the API answers 204).
 * A failed read leaves the banner hidden rather than blocking the screen.
 */
@Injectable({ providedIn: 'root' })
export class ActivePromotionStore {
  private readonly api = inject(PromotionsService);

  readonly terms = signal<PromotionTerms | null | undefined>(undefined);

  refresh(): void {
    this.api.getActivePromotion<PromotionTerms | null>().subscribe({
      next: (terms) => this.terms.set(terms ?? null),
      error: () => this.terms.set(undefined),
    });
  }
}
