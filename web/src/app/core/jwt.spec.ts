import { decodeJwt, rolesFromToken } from './jwt';

function tokenWith(payload: object): string {
  const encoded = btoa(JSON.stringify(payload)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
  return `header.${encoded}.sig`;
}

describe('jwt helpers', () => {
  it('reads tenant and roles from an access token', () => {
    const token = tokenWith({
      preferred_username: 'admin',
      tenant_id: 'ledgerly',
      realm_access: { roles: ['admin', 'agent', 'offline_access'] },
    });
    expect(decodeJwt(token)?.tenant_id).toBe('ledgerly');
    expect(rolesFromToken(token)).toEqual(['admin', 'agent']);
  });

  it('returns an empty role list for a missing token', () => {
    expect(rolesFromToken(null)).toEqual([]);
  });
});
