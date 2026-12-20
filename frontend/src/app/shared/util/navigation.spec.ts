import { safeReturnUrl } from './navigation';

describe('safeReturnUrl', () => {
  it('keeps in-app paths', () => {
    expect(safeReturnUrl('/pedidos/12?x=1')).toBe('/pedidos/12?x=1');
  });

  it('rejects anything that could leave the app', () => {
    for (const url of [
      'https://evil.example',
      '//evil.example',
      '/\\evil',
      'pedidos',
      '',
      null,
      undefined,
    ]) {
      expect(safeReturnUrl(url)).toBe('/');
    }
  });
});
