import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ApiService } from '../core/api.service';
import { ChatTurn } from '../core/models';

@Component({
  selector: 'app-qa-page',
  imports: [
    FormsModule,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
  ],
  template: `
    <section>
      <h1>Ask the knowledge base</h1>
      <p class="lede">Answers are grounded in the tenant help center. Citations point at the retrieved chunks.</p>
      <div class="thread">
        @for (turn of turns(); track $index) {
          <mat-card [class.user]="turn.role === 'user'" [class.assistant]="turn.role === 'assistant'">
            <div class="role">{{ turn.role === 'user' ? 'You' : 'Copilot' }}</div>
            <p>{{ turn.text }}</p>
            @if (turn.cached) {
              <span class="meta">Served from cache</span>
            }
            @if (turn.citations?.length) {
              <div class="citations">
                @for (citation of turn.citations; track citation.chunkId) {
                  <mat-card class="citation">
                    <strong>{{ citation.title }}</strong>
                    <span>chunk {{ citation.chunkIndex }} · score {{ citation.score.toFixed(2) }}</span>
                    <p>{{ citation.excerpt }}</p>
                  </mat-card>
                }
              </div>
            }
          </mat-card>
        }
      </div>
      @if (busy()) {
        <mat-progress-bar mode="indeterminate" />
      }
      @if (error()) {
        <p class="error">{{ error() }}</p>
      }
      <form (ngSubmit)="ask()">
        <mat-form-field appearance="outline" class="full">
          <mat-label>Question</mat-label>
          <textarea matInput rows="3" name="question" [(ngModel)]="question" required></textarea>
        </mat-form-field>
        <button mat-flat-button color="primary" type="submit" [disabled]="busy() || !question.trim()">Ask</button>
      </form>
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    h1 { margin-bottom: 4px; }
    .lede, .meta { color: #64748b; }
    .thread { display: grid; gap: 12px; margin: 16px 0; }
    mat-card { padding: 16px; }
    .user { background: #e0f2fe; }
    .role { font-size: 12px; text-transform: uppercase; letter-spacing: .08em; color: #0369a1; }
    .citations { display: grid; gap: 8px; margin-top: 12px; }
    .citation { background: #f8fafc; }
    .citation span { display: block; color: #64748b; font-size: 12px; }
    .full { width: 100%; }
    .error { color: #b91c1c; }
  `],
})
export class QaPageComponent {
  private readonly api = inject(ApiService);
  question = 'How long is the first-subscription refund window?';
  readonly turns = signal<ChatTurn[]>([]);
  readonly busy = signal(false);
  readonly error = signal('');

  ask(): void {
    const question = this.question.trim();
    if (!question || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.turns.update((turns) => [...turns, { role: 'user', text: question }]);
    this.api.ask(question).subscribe({
      next: (response) => {
        this.turns.update((turns) => [...turns, {
          role: 'assistant',
          text: response.answer,
          citations: response.citations,
          refused: response.refused,
          cached: response.cached,
        }]);
        this.busy.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.detail || 'The question could not be answered.');
        this.busy.set(false);
      },
    });
  }
}
