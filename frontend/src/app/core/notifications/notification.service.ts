import { inject, Injectable } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

export interface NotificationAction {
  readonly label: string;
  readonly handler: () => void;
}

/** Single place that shows snackbars, so duration, styling and accessibility are consistent. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, 'Cerrar', { duration: 4000, panelClass: 'snack-success' });
  }

  info(message: string): void {
    this.snackBar.open(message, 'Cerrar', { duration: 5000 });
  }

  error(message: string, action?: NotificationAction): void {
    const ref = this.snackBar.open(message, action?.label ?? 'Cerrar', {
      duration: action ? 10000 : 7000,
      panelClass: 'snack-error',
    });
    if (action) {
      ref.onAction().subscribe(action.handler);
    }
  }
}
