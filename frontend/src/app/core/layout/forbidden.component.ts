import { ChangeDetectionStrategy, Component } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';

@Component({
  selector: 'app-forbidden',
  imports: [EmptyStateComponent, MatButton, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-empty-state
      icon="lock"
      title="Sin permiso"
      message="Tu cuenta no tiene acceso a esta sección."
    >
      <a mat-flat-button routerLink="/">Ir al inicio</a>
    </app-empty-state>
  `,
})
export class ForbiddenComponent {}
