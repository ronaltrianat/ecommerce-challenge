import type { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** At most `places` decimal places (prices: 2). Empty values are left to `Validators.required`. */
export function maxDecimals(places: number): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const value: unknown = control.value;
    if (value === null || value === undefined || value === '') {
      return null;
    }
    const text = String(value);
    const index = text.indexOf('.');
    return index >= 0 && text.length - index - 1 > places ? { decimals: { places } } : null;
  };
}

export function integerOnly(control: AbstractControl): ValidationErrors | null {
  const value: unknown = control.value;
  if (value === null || value === undefined || value === '') {
    return null;
  }
  return Number.isInteger(Number(value)) ? null : { integer: true };
}

export function notZero(control: AbstractControl): ValidationErrors | null {
  return Number(control.value) === 0 ? { notZero: true } : null;
}

/** Control validator: the value must equal the sibling control `otherKey` (revalidate it when that one changes). */
export function sameAs(otherKey: string): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const other = control.parent?.get(otherKey);
    return other && control.value !== other.value ? { mismatch: true } : null;
  };
}

/** Group validator: `endKey` must be strictly after `startKey` (datetime-local strings compare lexically). */
export function endAfterStart(startKey: string, endKey: string): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const start = String(group.get(startKey)?.value ?? '');
    const end = String(group.get(endKey)?.value ?? '');
    return start && end && end <= start ? { windowOrder: true } : null;
  };
}
