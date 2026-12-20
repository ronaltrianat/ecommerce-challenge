import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { host } from '../../../testing/dom';
import { PromotionBannerComponent } from './promotion-banner.component';

describe('PromotionBannerComponent', () => {
  function setup() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PromotionBannerComponent);
    fixture.detectChanges();
    return { fixture, http: TestBed.inject(HttpTestingController) };
  }

  it('shows nothing until the terms are known', () => {
    const { fixture } = setup();
    expect(host(fixture).textContent?.trim()).toBe('');
  });

  it('shows "Sin promoción vigente" on 204', async () => {
    const { fixture, http } = setup();
    http
      .expectOne('/api/v1/promotions/active')
      .flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    expect(host(fixture).textContent).toContain('Sin promoción vigente');
  });

  it('describes the promotion in force', async () => {
    const { fixture, http } = setup();
    http.expectOne('/api/v1/promotions/active').flush({
      id: 1,
      startsAt: '2026-12-01T00:00:00Z',
      endsAt: '2026-12-31T00:00:00Z',
      basePct: 10,
      randomPct: 50,
      frequentBonusPct: 5,
      frequentMinOrders: 3,
      frequentWindowDays: 90,
    });
    await fixture.whenStable();
    const text = host(fixture).textContent ?? '';
    expect(text).toContain(
      'Promoción vigente: 10% (50% en pedido aleatorio, +5% clientes frecuentes) hasta',
    );
  });
});
