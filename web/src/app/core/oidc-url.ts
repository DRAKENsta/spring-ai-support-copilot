import { UrlTree, Router } from '@angular/router';

const OIDC_QUERY_PARAMS = new Set([
  'code',
  'state',
  'session_state',
  'iss',
  'error',
  'error_description',
]);

export function hasOidcQueryParams(url: string): boolean {
  const query = url.includes('?') ? url.slice(url.indexOf('?') + 1) : '';
  const params = new URLSearchParams(query.split('#')[0]);
  return [...params.keys()].some((key) => OIDC_QUERY_PARAMS.has(key));
}

export function stripOidcQueryFromLocation(): void {
  const url = new URL(window.location.href);
  let changed = false;
  for (const key of [...url.searchParams.keys()]) {
    if (OIDC_QUERY_PARAMS.has(key)) {
      url.searchParams.delete(key);
      changed = true;
    }
  }
  if (!changed) {
    return;
  }
  const clean = `${url.pathname}${url.search}${url.hash}`;
  window.history.replaceState(window.history.state, '', clean);
}

export function urlTreeWithoutOidcParams(url: string, router: Router): UrlTree | null {
  if (!hasOidcQueryParams(url)) {
    return null;
  }
  const tree = router.parseUrl(url);
  for (const key of Object.keys(tree.queryParams)) {
    if (OIDC_QUERY_PARAMS.has(key)) {
      delete tree.queryParams[key];
    }
  }
  const segments = tree.root.children['primary']?.segments.map((segment) => segment.path) ?? [];
  if (segments.length === 0) {
    return router.createUrlTree(['/qa'], { queryParams: tree.queryParams });
  }
  return tree;
}
