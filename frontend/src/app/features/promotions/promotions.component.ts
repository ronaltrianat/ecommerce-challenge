import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIcon } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { PromotionsService } from '../../api/generated/endpoints';
import type { PromotionResponse } from '../../api/generated/models';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatDateTime, formatPercent } from '../../shared/util/format';
import { errorText } from '../../shared/util/problem-details';
import { ActivePromotionStore } from './active-promotion.store';
import {
  PromotionFormDialogComponent,
  type PromotionFormData,
} from './promotion-form-dialog.component';

@Component({
  selector: 'app-promotions',
  imports: [
    MatTableModule,
    MatButton,
    MatIconButton,
    MatIcon,
    MatTooltip,
    PageHeaderComponent,
    DataStateComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './promotions.component.html',
})
export class PromotionsComponent {
  private readonly api = inject(PromotionsService);
  private readonly dialog = inject(MatDialog);
  private readonly active = inject(ActivePromotionStore);

  protected readonly promotions = rxResource({ stream: () => this.api.listPromotions() });
  protected readonly rows = computed(() =>
    this.promotions.hasValue() ? this.promotions.value() : [],
  );
  protected readonly error = computed(() => errorText(this.promotions.error()));
  protected readonly columns = [
    'name',
    'window',
    'basePct',
    'randomPct',
    'frequent',
    'status',
    'actions',
  ];

  protected readonly formatPercent = formatPercent;
  protected readonly formatDateTime = formatDateTime;

  protected open(promotion?: PromotionResponse): void {
    this.dialog
      .open<PromotionFormDialogComponent, PromotionFormData, PromotionResponse>(
        PromotionFormDialogComponent,
        {
          data: { promotion },
          width: '640px',
          maxWidth: '95vw',
        },
      )
      .afterClosed()
      .subscribe((saved) => {
        if (saved) {
          this.promotions.reload();
          this.active.refresh();
        }
      });
  }
}
