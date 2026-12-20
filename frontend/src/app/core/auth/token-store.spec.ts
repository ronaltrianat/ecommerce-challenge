import { TestBed } from '@angular/core/testing';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';
import { TokenStore } from './token-store';

describe('TokenStore', () => {
  beforeEach(() => sessionStorage.clear());

  it('keeps the token in memory and mirrors it to sessionStorage', () => {
    const store = TestBed.inject(TokenStore);
    store.set('abc');
    expect(store.get()).toBe('abc');
    expect(sessionStorage.getItem(TOKEN_STORAGE_KEY)).toBe('abc');
  });

  it('restores the token after a reload (new instance)', () => {
    sessionStorage.setItem(TOKEN_STORAGE_KEY, 'persisted');
    expect(new TokenStore().get()).toBe('persisted');
  });

  it('clear removes it everywhere', () => {
    const store = TestBed.inject(TokenStore);
    store.set('abc');
    store.clear();
    expect(store.get()).toBeNull();
    expect(sessionStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
  });

  it('degrades to memory when storage is unavailable', () => {
    const spy = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('denied');
    });
    const store = new TokenStore();
    expect(() => store.set('abc')).not.toThrow();
    expect(store.get()).toBe('abc');
    spy.mockRestore();
  });
});
