import { Injectable } from '@angular/core';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';

/**
 * Keeps the access token in memory and mirrors it to `sessionStorage` so a page reload keeps the session
 * (but closing the tab does not). Storage failures (private mode, disabled storage) degrade to memory only.
 */
@Injectable({ providedIn: 'root' })
export class TokenStore {
  private memory: string | null = null;

  get(): string | null {
    if (this.memory) {
      return this.memory;
    }
    try {
      this.memory = sessionStorage.getItem(TOKEN_STORAGE_KEY);
    } catch {
      this.memory = null;
    }
    return this.memory;
  }

  set(token: string): void {
    this.memory = token;
    try {
      sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
    } catch {
      // Memory copy is enough for this tab.
    }
  }

  clear(): void {
    this.memory = null;
    try {
      sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch {
      // Nothing to clean up.
    }
  }
}
