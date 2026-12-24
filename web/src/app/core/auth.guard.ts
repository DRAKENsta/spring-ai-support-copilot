import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { urlTreeWithoutOidcParams } from './oidc-url';

export const authGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.init();
  if (auth.isAuthenticated()) {
    return urlTreeWithoutOidcParams(state.url, router) ?? true;
  }
  return router.createUrlTree(['/login']);
};

export const adminGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.init();
  if (auth.isAuthenticated() && auth.isAdmin()) {
    return urlTreeWithoutOidcParams(state.url, router) ?? true;
  }
  if (!auth.isAuthenticated()) {
    return router.createUrlTree(['/login']);
  }
  return router.createUrlTree(['/qa']);
};
