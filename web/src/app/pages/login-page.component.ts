import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-login-page',
  imports: [MatButtonModule, MatCardModule],
  template: `
    <main class="login">
      <mat-card>
        <p class="eyebrow">Ledgerly Support</p>
        <h1>Support Copilot</h1>
        <p class="lede">
          Sign in with Keycloak to ask the billing knowledge base, triage tickets, and manage documents.
        </p>
        <button mat-flat-button color="primary" (click)="signIn()">Sign in with Keycloak</button>
        <p class="hint">Demo users: agent / agent and admin / admin. Tenant comes from the access token.</p>
      </mat-card>
    </main>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    .login { min-height: 100vh; display: grid; place-items: center; background: #0f172a; padding: 24px; }
    mat-card { max-width: 460px; padding: 28px; }
    .eyebrow { text-transform: uppercase; letter-spacing: .12em; color: #0369a1; font-size: 12px; margin: 0 0 8px; }
    h1 { margin: 0 0 12px; }
    .lede, .hint { color: #475569; }
    .hint { font-size: 13px; margin-top: 16px; }
  `],
})
export class LoginPageComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  async ngOnInit(): Promise<void> {
    await this.auth.init();
    if (this.auth.isAuthenticated()) {
      await this.router.navigateByUrl('/qa');
    }
  }

  signIn(): void {
    this.auth.login();
  }
}
