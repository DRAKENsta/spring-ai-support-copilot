import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { hasOidcQueryParams, urlTreeWithoutOidcParams } from './oidc-url';

describe('oidc url cleanup', () => {
  it('detects the leftover issuer query parameter', () => {
    expect(hasOidcQueryParams('/qa?iss=http://localhost:8180/realms/ledgerly')).toBeTrue();
    expect(hasOidcQueryParams('/qa')).toBeFalse();
  });

  it('drops Keycloak callback parameters and keeps the route', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const router = TestBed.inject(Router);
    const tree = urlTreeWithoutOidcParams(
      '/qa?iss=http://localhost:8180/realms/ledgerly&code=abc&state=xyz',
      router,
    );
    expect(tree).not.toBeNull();
    expect(router.serializeUrl(tree!)).toBe('/qa');
  });
});
