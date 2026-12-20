import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import {
  MatCard,
  MatCardContent,
  MatCardHeader,
  MatCardSubtitle,
  MatCardTitle,
} from '@angular/material/card';

/** Centered card used by the login and register screens. */
@Component({
  selector: 'app-auth-layout',
  imports: [MatCard, MatCardHeader, MatCardTitle, MatCardSubtitle, MatCardContent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="wrapper">
      <mat-card class="card" appearance="outlined">
        <mat-card-header>
          <mat-card-title>
            <h1>{{ title() }}</h1>
          </mat-card-title>
          @if (subtitle()) {
            <mat-card-subtitle>{{ subtitle() }}</mat-card-subtitle>
          }
        </mat-card-header>
        <mat-card-content>
          <ng-content />
        </mat-card-content>
      </mat-card>
    </main>
  `,
  styles: `
    .wrapper {
      min-height: 100%;
      display: grid;
      place-items: center;
      padding: 16px;
      box-sizing: border-box;
    }
    .card {
      width: 100%;
      max-width: 420px;
      padding: 8px;
    }
    h1 {
      font: var(--mat-sys-headline-small);
    }
    mat-card-content {
      padding-top: 16px;
    }
  `,
})
export class AuthLayoutComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
}
