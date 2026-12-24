import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatToolbarModule } from '@angular/material/toolbar';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule, MatIconModule],
  template: `
    <mat-toolbar class="top">
      <span class="brand">Ledgerly Support Copilot</span>
      <nav>
        <a mat-button routerLink="/qa" routerLinkActive="active">Ask</a>
        <a mat-button routerLink="/triage" routerLinkActive="active">Triage</a>
        @if (auth.isAdmin()) {
          <a mat-button routerLink="/documents" routerLinkActive="active">Documents</a>
        }
      </nav>
      <span class="spacer"></span>
      <span class="who">{{ auth.username() }} · {{ auth.tenantId() }} · {{ auth.roles().join(', ') }}</span>
      <button mat-stroked-button (click)="auth.logout()">Sign out</button>
    </mat-toolbar>
    <main>
      <router-outlet />
    </main>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    .top {
      background: #0f172a;
      color: #f8fafc;
      gap: 8px;
      --mat-button-text-label-text-color: #f8fafc;
      --mat-button-outlined-label-text-color: #f8fafc;
      --mat-button-outlined-outline-color: #94a3b8;
    }
    .brand { font-weight: 600; margin-right: 16px; }
    nav { display: flex; gap: 4px; }
    nav a, .top button { color: #f8fafc; }
    .active { background: rgba(255,255,255,.12); }
    .spacer { flex: 1; }
    .who { font-size: 13px; opacity: .85; margin-right: 12px; }
    main { padding: 24px; max-width: 1100px; margin: 0 auto; }
    @media (max-width: 800px) {
      .who { display: none; }
      main { padding: 16px; }
    }
  `],
})
export class ShellComponent {
  readonly auth = inject(AuthService);
}
