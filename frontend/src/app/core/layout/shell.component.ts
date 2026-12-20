import { BreakpointObserver } from '@angular/cdk/layout';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  type ElementRef,
  inject,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { MatDialog } from '@angular/material/dialog';
import { MatIconButton, MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatSidenav, MatSidenavContainer, MatSidenavContent } from '@angular/material/sidenav';
import { MatToolbar } from '@angular/material/toolbar';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { navItemsFor } from './nav-items';

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbar,
    MatSidenav,
    MatSidenavContainer,
    MatSidenavContent,
    MatIcon,
    MatIconButton,
    MatButton,
    MatMenu,
    MatMenuItem,
    MatMenuTrigger,
  ],
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShellComponent {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly sidenav = viewChild.required(MatSidenav);
  private readonly main = viewChild.required<ElementRef<HTMLElement>>('main');

  protected readonly isHandset = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 900px)')
      .pipe(map((state) => state.matches)),
    { initialValue: false },
  );
  protected readonly navItems = computed(() => navItemsFor(this.auth.claims()?.roles ?? []));
  protected readonly displayName = computed(
    () => this.auth.profile()?.fullName || this.auth.email(),
  );
  protected readonly roleLabel = computed(() =>
    this.auth.isAdmin() ? 'Administrador' : 'Cliente',
  );

  constructor() {
    this.auth
      .loadProfile()
      .pipe(takeUntilDestroyed())
      .subscribe({ error: () => undefined });
    // On narrow screens the drawer overlays the page: close it after navigating.
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        // Screen readers and keyboard users start at the new page's content after every navigation.
        this.main().nativeElement.focus({ preventScroll: true });
        if (this.isHandset()) {
          void this.sidenav().close();
        }
      });
  }

  protected async changePassword(): Promise<void> {
    const { ChangePasswordDialogComponent } =
      await import('../../features/profile/change-password-dialog.component');
    this.dialog.open(ChangePasswordDialogComponent, { width: '440px', maxWidth: '95vw' });
  }

  protected logout(): void {
    this.auth.logout();
  }
}
