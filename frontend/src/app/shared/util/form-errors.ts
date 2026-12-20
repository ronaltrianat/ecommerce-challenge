import type { AbstractControl, FormGroup, ValidationErrors } from '@angular/forms';
import type { FieldError } from './problem-details';

/** Spanish text for the validation errors produced by the built-in and custom validators. */
export function validationMessage(errors: ValidationErrors | null): string {
  if (!errors) {
    return '';
  }
  if (errors['required']) return 'Este campo es obligatorio.';
  if (errors['email']) return 'Ingresa un correo válido.';
  if (errors['maxlength'])
    return `Máximo ${(errors['maxlength'] as { requiredLength: number }).requiredLength} caracteres.`;
  if (errors['minlength'])
    return `Mínimo ${(errors['minlength'] as { requiredLength: number }).requiredLength} caracteres.`;
  if (errors['min']) return `El valor mínimo es ${(errors['min'] as { min: number }).min}.`;
  if (errors['max']) return `El valor máximo es ${(errors['max'] as { max: number }).max}.`;
  if (errors['pattern']) return 'El formato no es válido.';
  if (errors['decimals']) return 'Usa máximo 2 decimales.';
  if (errors['integer']) return 'Debe ser un número entero.';
  if (errors['notZero']) return 'El valor no puede ser cero.';
  if (errors['mismatch']) return 'Los valores no coinciden.';
  if (errors['windowOrder']) return 'La fecha de fin debe ser posterior a la de inicio.';
  if (errors['server']) return String(errors['server']);
  return 'Valor inválido.';
}

export function controlMessage(control: AbstractControl | null): string {
  return control && control.invalid ? validationMessage(control.errors) : '';
}

/**
 * Puts the server's field errors (`errors[]` of a 400 ProblemDetail) on the matching controls.
 * Returns the ones that match no control so the caller can show them elsewhere.
 */
export function applyServerErrors(form: FormGroup, errors: readonly FieldError[]): FieldError[] {
  const unmatched: FieldError[] = [];
  for (const error of errors) {
    const control = form.get(error.field);
    if (control) {
      control.setErrors({ server: error.message });
      control.markAsTouched();
    } else {
      unmatched.push(error);
    }
  }
  return unmatched;
}
