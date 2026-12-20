import { FormControl, FormGroup } from '@angular/forms';
import { applyServerErrors, controlMessage, validationMessage } from './form-errors';
import { endAfterStart, integerOnly, maxDecimals, notZero, sameAs } from './validators';

describe('validators', () => {
  it('maxDecimals(2) accepts prices with up to two decimals', () => {
    const validator = maxDecimals(2);
    expect(validator(new FormControl(10))).toBeNull();
    expect(validator(new FormControl(10.5))).toBeNull();
    expect(validator(new FormControl(10.99))).toBeNull();
    expect(validator(new FormControl(10.999))).toEqual({ decimals: { places: 2 } });
    expect(validator(new FormControl(null))).toBeNull();
  });

  it('integerOnly and notZero', () => {
    expect(integerOnly(new FormControl(3))).toBeNull();
    expect(integerOnly(new FormControl(3.5))).toEqual({ integer: true });
    expect(notZero(new FormControl(0))).toEqual({ notZero: true });
    expect(notZero(new FormControl(-2))).toBeNull();
  });

  it('sameAs compares with a sibling control', () => {
    const form = new FormGroup({
      password: new FormControl('abc'),
      confirm: new FormControl('abd', sameAs('password')),
    });
    form.controls.confirm.updateValueAndValidity();
    expect(form.controls.confirm.errors).toEqual({ mismatch: true });
    form.controls.confirm.setValue('abc');
    expect(form.controls.confirm.errors).toBeNull();
  });

  it('endAfterStart requires a strictly later end', () => {
    const validator = endAfterStart('start', 'end');
    const group = (start: string, end: string) =>
      new FormGroup({ start: new FormControl(start), end: new FormControl(end) });
    expect(validator(group('2026-01-01T10:00', '2026-01-01T11:00'))).toBeNull();
    expect(validator(group('2026-01-01T10:00', '2026-01-01T10:00'))).toEqual({ windowOrder: true });
    expect(validator(group('2026-01-01T10:00', ''))).toBeNull();
  });
});

describe('form errors', () => {
  it('translates built-in validation errors to Spanish', () => {
    expect(validationMessage({ required: true })).toBe('Este campo es obligatorio.');
    expect(validationMessage({ email: true })).toBe('Ingresa un correo válido.');
    expect(validationMessage({ maxlength: { requiredLength: 40, actualLength: 41 } })).toBe(
      'Máximo 40 caracteres.',
    );
    expect(validationMessage({ min: { min: 0, actual: -1 } })).toBe('El valor mínimo es 0.');
    expect(validationMessage({ decimals: { places: 2 } })).toBe('Usa máximo 2 decimales.');
    expect(validationMessage(null)).toBe('');
  });

  it('controlMessage is empty for valid controls', () => {
    expect(controlMessage(new FormControl('ok'))).toBe('');
  });

  it('applyServerErrors puts server messages on matching controls and returns the rest', () => {
    const form = new FormGroup({ sku: new FormControl('A') });
    const unmatched = applyServerErrors(form, [
      { field: 'sku', message: 'taken' },
      { field: 'unknown', message: 'x' },
    ]);
    expect(form.controls.sku.errors).toEqual({ server: 'taken' });
    expect(unmatched).toEqual([{ field: 'unknown', message: 'x' }]);
    expect(validationMessage(form.controls.sku.errors)).toBe('taken');
  });
});
