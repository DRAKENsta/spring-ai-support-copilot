import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ApiService } from '../core/api.service';
import { TriageResponse } from '../core/models';

@Component({
  selector: 'app-triage-page',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatProgressBarModule],
  template: `
    <section>
      <h1>Triage a ticket</h1>
      <p class="lede">Classify category, priority, sentiment, and team, then draft a knowledge-base reply.</p>
      <form (ngSubmit)="triage()">
        <mat-form-field appearance="outline" class="full">
          <mat-label>Subject</mat-label>
          <input matInput name="subject" [(ngModel)]="subject" required />
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Ticket body</mat-label>
          <textarea matInput rows="6" name="body" [(ngModel)]="body" required></textarea>
        </mat-form-field>
        <button mat-flat-button color="primary" type="submit" [disabled]="busy()">Triage</button>
      </form>
      @if (busy()) {
        <mat-progress-bar mode="indeterminate" />
      }
      @if (error()) {
        <p class="error">{{ error() }}</p>
      }
      @if (result(); as triage) {
        <div class="grid">
          <mat-card><span>Category</span><strong>{{ triage.category }}</strong></mat-card>
          <mat-card><span>Priority</span><strong>{{ triage.priority }}</strong></mat-card>
          <mat-card><span>Sentiment</span><strong>{{ triage.sentiment }}</strong></mat-card>
          <mat-card><span>Team</span><strong>{{ triage.suggestedTeam }}</strong></mat-card>
        </div>
        <mat-card class="reply">
          <span>Drafted reply</span>
          <p>{{ triage.draftedReply }}</p>
          @if (triage.fallbackUsed) {
            <p class="lede">The model output was invalid, so the keyword fallback was used.</p>
          }
        </mat-card>
        @if (triage.citations.length) {
          <h2>Citations</h2>
          @for (citation of triage.citations; track citation.chunkId) {
            <mat-card class="citation">
              <strong>{{ citation.title }}</strong>
              <span>chunk {{ citation.chunkIndex }}</span>
              <p>{{ citation.excerpt }}</p>
            </mat-card>
          }
        }
      }
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    .lede, span { color: #64748b; }
    .full { width: 100%; }
    .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin: 16px 0; }
    mat-card { padding: 16px; }
    strong { display: block; margin-top: 4px; }
    .reply, .citation { margin-top: 12px; }
    .error { color: #b91c1c; }
    @media (max-width: 800px) { .grid { grid-template-columns: 1fr 1fr; } }
  `],
})
export class TriagePageComponent {
  private readonly api = inject(ApiService);
  subject = 'Charged twice for March invoice';
  body = 'I was billed twice for INV-2026-000184. Please refund the duplicate charge immediately.';
  readonly busy = signal(false);
  readonly error = signal('');
  readonly result = signal<TriageResponse | null>(null);

  triage(): void {
    this.busy.set(true);
    this.error.set('');
    this.api.triage(this.subject, this.body).subscribe({
      next: (response) => {
        this.result.set(response);
        this.busy.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.detail || 'The ticket could not be triaged.');
        this.busy.set(false);
      },
    });
  }
}
