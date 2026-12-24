export interface AccessTokenClaims {
  sub?: string;
  preferred_username?: string;
  tenant_id?: string;
  realm_access?: { roles?: string[] };
}

export function decodeJwt(token: string | null): AccessTokenClaims | null {
  if (!token) {
    return null;
  }
  const parts = token.split('.');
  if (parts.length < 2) {
    return null;
  }
  try {
    const normalized = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = normalized + '='.repeat((4 - (normalized.length % 4)) % 4);
    return JSON.parse(atob(padded)) as AccessTokenClaims;
  } catch {
    return null;
  }
}

export function rolesFromToken(token: string | null): string[] {
  const claims = decodeJwt(token);
  return (claims?.realm_access?.roles ?? [])
    .map((role) => role.toLowerCase())
    .filter((role) => role === 'agent' || role === 'admin');
}
