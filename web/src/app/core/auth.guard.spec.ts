import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { adminGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('adminGuard', () => {
  it('sends agents back to Q&A', async () => {
    await TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            isReady: () => true,
            isAuthenticated: () => true,
            isAdmin: () => false,
            init: async () => undefined,
          },
        },
      ],
    }).compileComponents();

    const result = await TestBed.runInInjectionContext(() => adminGuard({} as never, { url: '/documents' } as never));
    const router = TestBed.inject(Router);
    expect(router.serializeUrl(result as never)).toBe('/qa');
  });
});
