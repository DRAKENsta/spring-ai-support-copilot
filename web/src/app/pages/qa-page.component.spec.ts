import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { of } from 'rxjs';
import { ApiService } from '../core/api.service';
import { QaPageComponent } from './qa-page.component';

describe('QaPageComponent', () => {
  it('renders citations from a grounded answer', async () => {
    await TestBed.configureTestingModule({
      imports: [QaPageComponent],
      providers: [
        provideNoopAnimations(),
        {
          provide: ApiService,
          useValue: {
            ask: () => of({
              answer: 'The first-subscription refund window is 14 days.',
              refused: false,
              citations: [{
                documentId: 'doc-1',
                title: 'refunds-and-credits.md',
                chunkId: 'chunk-1',
                chunkIndex: 0,
                score: 0.71,
                excerpt: 'The first-subscription refund window is 14 days.',
              }],
              cached: false,
              retrievalContextHash: 'abc',
            }),
          },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(QaPageComponent);
    fixture.componentInstance.ask();
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('14 days');
    expect(text).toContain('refunds-and-credits.md');
    expect(text).toContain('chunk 0');
  });
});
