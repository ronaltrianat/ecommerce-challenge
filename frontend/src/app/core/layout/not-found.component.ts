import { ChangeDetectionStrategy, Component } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';

@Component({
  selector: 'app-not-found',
  imports: [EmptyStateComponent, MatButton, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-empty-state
      icon="travel_explore"
      title="Página no encontrada"
      message="La dirección que buscas no existe o fue movida."
    >
      <a mat-flat-button routerLink="/">Ir al inicio</a>
    </app-empty-state>
  `,
})
export class NotFoundComponent {}
