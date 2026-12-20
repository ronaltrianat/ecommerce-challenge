import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import type { PromotionResponse } from '../../api/generated/models';
import { buttonByText, host, type } from '../../../testing/dom';
import { NotificationService } from '../../core/notifications/notification.service';
import {
  PromotionFormDialogComponent,
  type PromotionFormData,
} from './promotion-form-dialog.component';

const PROMOTION: PromotionResponse = {
  id: 2,
  name: 'Diciembre',
  startsAt: '2026-12-01T00:00:00Z',
  endsAt: '2026-12-31T00:00:00Z',
  basePct: 10,
  randomPct: 50,
  frequentBonusPct: 5,
  frequentMinOrders: 3,
  frequentWindowDays: 90,
  active: true,
  version: 7,
  inForceNow: true,
};

describe('PromotionFormDialogComponent', () => {
  function setup(data: PromotionFormData) {
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [PromotionFormDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: MAT_DIALOG_DATA, useValue: data },
        {
          provide: NotificationService,
          useValue: { success: vi.fn(), info: vi.fn(), error: vi.fn() },
        },
      ],
    });
    const fixture = TestBed.createComponent(PromotionFormDialogComponent);
    fixture.detectChanges();
    const root = host(fixture);
    const submit = async () => {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
      fixture.detectChanges();
    };
    return { fixture, root, submit, dialogRef, http: TestBed.inject(HttpTestingController) };
  }

  it('loads the promotion and sends its version on save', async () => {
    const { submit, http, dialogRef } = setup({ promotion: PROMOTION });
    await submit();
    const request = http.expectOne('/api/v1/promotions/2');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toMatchObject({
      name: 'Diciembre',
      basePct: 10,
      randomPct: 50,
      version: 7,
    });
    expect(new Date(request.request.body.startsAt).toISOString()).toBe('2026-12-01T00:00:00.000Z');
    request.flush({ ...PROMOTION, version: 8 });
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('blocks an end date that is not after the start', async () => {
    const { root, submit, http } = setup({ promotion: PROMOTION });
    type(
      root.querySelector<HTMLInputElement>('input[formcontrolname=endsAt]')!,
      root.querySelector<HTMLInputElement>('input[formcontrolname=startsAt]')!.value,
    );
    await submit();
    expect(root.textContent).toContain('La fecha de fin debe ser posterior a la de inicio.');
    http.expectNone('/api/v1/promotions/2');
  });

  it('rejects percentages outside 0..100', async () => {
    const { root, submit, http } = setup({ promotion: PROMOTION });
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=randomPct]')!, '120');
    await submit();
    expect(root.textContent).toContain('El valor máximo es 100.');
    http.expectNone('/api/v1/promotions/2');
  });

  it('explains an overlapping window returned by the server', async () => {
    const { root, submit, fixture, http } = setup({});
    type(root.querySelector<HTMLInputElement>('input[formcontrolname=name]')!, 'Nueva');
    type(
      root.querySelector<HTMLInputElement>('input[formcontrolname=startsAt]')!,
      '2026-12-01T00:00',
    );
    type(
      root.querySelector<HTMLInputElement>('input[formcontrolname=endsAt]')!,
      '2026-12-31T00:00',
    );
    await submit();
    http
      .expectOne('/api/v1/promotions')
      .flush({ code: 'promotion_overlap', detail: 'x' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain(
      'Otra promoción activa se cruza',
    );
  });

  it('offers to reload after a concurrent modification', async () => {
    const { root, submit, fixture, http } = setup({ promotion: PROMOTION });
    await submit();
    http
      .expectOne('/api/v1/promotions/2')
      .flush(
        { code: 'concurrent_modification', detail: 'x' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();
    fixture.detectChanges();
    buttonByText(root, 'Recargar').click();
    http.expectOne('/api/v1/promotions/2').flush({ ...PROMOTION, basePct: 20, version: 9 });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelector<HTMLInputElement>('input[formcontrolname=basePct]')!.value).toBe(
      '20',
    );

    await submit();
    expect(http.expectOne('/api/v1/promotions/2').request.body.version).toBe(9);
  });
});
