import { Injectable, computed, signal } from '@angular/core';
import { AuthConfig, OAuthService } from 'angular-oauth2-oidc';
import { environment } from '../../environments/environment';
import { decodeJwt, rolesFromToken } from './jwt';
import { stripOidcQueryFromLocation } from './oidc-url';

const authConfig: AuthConfig = {
  issuer: environment.issuer,
  clientId: environment.clientId,
  redirectUri: window.location.origin,
  postLogoutRedirectUri: window.location.origin,
  responseType: 'code',
  scope: 'openid profile email',
  requireHttps: false,
  showDebugInformation: false,
  strictDiscoveryDocumentValidation: false,
  useSilentRefresh: false,
};

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly ready = signal(false);
  private readonly authenticated = signal(false);

  readonly isReady = this.ready.asReadonly();
  readonly isAuthenticated = this.authenticated.asReadonly();
  readonly username = computed(() => decodeJwt(this.oauth.getAccessToken())?.preferred_username ?? '');
  readonly tenantId = computed(() => decodeJwt(this.oauth.getAccessToken())?.tenant_id ?? '');
  readonly roles = computed(() => rolesFromToken(this.oauth.getAccessToken()));
  readonly isAdmin = computed(() => this.roles().includes('admin'));

  private initPromise?: Promise<void>;

  constructor(private readonly oauth: OAuthService) {}

  init(): Promise<void> {
    if (!this.initPromise) {
      this.initPromise = this.doInit();
    }
    return this.initPromise;
  }

  private async doInit(): Promise<void> {
    this.oauth.configure(authConfig);
    await this.oauth.loadDiscoveryDocumentAndTryLogin();
    this.authenticated.set(this.oauth.hasValidAccessToken());
    stripOidcQueryFromLocation();
    this.ready.set(true);
  }

  login(): void {
    this.oauth.initCodeFlow();
  }

  logout(): void {
    this.oauth.logOut();
    this.authenticated.set(false);
  }

  accessToken(): string | null {
    return this.oauth.getAccessToken();
  }
}
