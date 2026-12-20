import type { ComponentFixture } from '@angular/core/testing';

export function host(fixture: ComponentFixture<unknown>): HTMLElement {
  return fixture.nativeElement as HTMLElement;
}

/** Types into an input the way a user would, so reactive forms see the change. */
export function type(element: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  element.value = value;
  element.dispatchEvent(new Event('input', { bubbles: true }));
}

/** First button whose visible text contains `text`. */
export function buttonByText(root: HTMLElement, text: string): HTMLButtonElement {
  const button = Array.from(root.querySelectorAll('button')).find((b) =>
    b.textContent?.includes(text),
  );
  if (!button) {
    throw new Error(`No button with text "${text}"`);
  }
  return button;
}
