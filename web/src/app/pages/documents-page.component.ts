import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { ApiService } from '../core/api.service';
import { DocumentResponse } from '../core/models';

@Component({
  selector: 'app-documents-page',
  imports: [
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
    MatTableModule,
  ],
  template: `
    <section>
      <h1>Knowledge-base documents</h1>
      <p class="lede">Admin-only ingestion. Uploads are parsed, chunked, and indexed asynchronously.</p>
      <mat-card class="upload">
        <mat-form-field appearance="outline">
          <mat-label>Title</mat-label>
          <input matInput [(ngModel)]="title" name="title" />
        </mat-form-field>
        <input type="file" (change)="onFile($event)" accept=".md,.markdown,.pdf,.html,.htm,.txt" />
        <button mat-flat-button color="primary" (click)="upload()" [disabled]="!file || busy()">Upload and index</button>
      </mat-card>
      @if (jobStatus()) {
        <p class="status">Ingestion status: <strong>{{ jobStatus() }}</strong></p>
        <mat-progress-bar mode="indeterminate" />
      }
      @if (error()) {
        <p class="error">{{ error() }}</p>
      }
      <table mat-table [dataSource]="documents()" class="docs">
        <ng-container matColumnDef="title">
          <th mat-header-cell *matHeaderCellDef>Title</th>
          <td mat-cell *matCellDef="let doc">{{ doc.title }}</td>
        </ng-container>
        <ng-container matColumnDef="status">
          <th mat-header-cell *matHeaderCellDef>Status</th>
          <td mat-cell *matCellDef="let doc">{{ doc.status }}</td>
        </ng-container>
        <ng-container matColumnDef="version">
          <th mat-header-cell *matHeaderCellDef>Version</th>
          <td mat-cell *matCellDef="let doc">{{ doc.currentVersion }}</td>
        </ng-container>
        <ng-container matColumnDef="updated">
          <th mat-header-cell *matHeaderCellDef>Updated</th>
          <td mat-cell *matCellDef="let doc">{{ doc.updatedAt | date:'short' }}</td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let doc">
            <button mat-button (click)="reindex(doc)">Re-index</button>
            <button mat-button color="warn" (click)="remove(doc)">Delete</button>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns"></tr>
      </table>
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    .lede, .status { color: #64748b; }
    .upload { display: flex; gap: 12px; align-items: center; padding: 16px; margin: 16px 0; flex-wrap: wrap; }
    .docs { width: 100%; margin-top: 16px; }
    .error { color: #b91c1c; }
  `],
})
export class DocumentsPageComponent implements OnInit {
  private readonly api = inject(ApiService);
  readonly documents = signal<DocumentResponse[]>([]);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly jobStatus = signal('');
  readonly columns = ['title', 'status', 'version', 'updated', 'actions'];
  title = '';
  file: File | null = null;

  ngOnInit(): void {
    this.refresh();
  }

  onFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.file = input.files?.[0] ?? null;
    if (this.file && !this.title) {
      this.title = this.file.name;
    }
  }

  upload(): void {
    if (!this.file) {
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.api.upload(this.file, this.title || this.file.name).subscribe({
      next: (accepted) => this.poll(accepted.jobId),
      error: (err) => {
        this.error.set(err?.error?.detail || 'Upload failed.');
        this.busy.set(false);
      },
    });
  }

  reindex(doc: DocumentResponse): void {
    this.busy.set(true);
    this.api.reindex(doc.id).subscribe({
      next: (accepted) => this.poll(accepted.jobId),
      error: (err) => {
        this.error.set(err?.error?.detail || 'Re-index failed.');
        this.busy.set(false);
      },
    });
  }

  remove(doc: DocumentResponse): void {
    this.api.delete(doc.id).subscribe({
      next: () => this.refresh(),
      error: (err) => this.error.set(err?.error?.detail || 'Delete failed.'),
    });
  }

  private poll(jobId: string): void {
    this.jobStatus.set('QUEUED');
    const timer = setInterval(() => {
      this.api.job(jobId).subscribe({
        next: (job) => {
          this.jobStatus.set(job.status);
          if (job.status === 'COMPLETED' || job.status === 'FAILED') {
            clearInterval(timer);
            this.busy.set(false);
            if (job.status === 'FAILED') {
              this.error.set(job.errorMessage || 'Ingestion failed.');
            }
            this.jobStatus.set(job.status === 'COMPLETED' ? '' : job.status);
            this.refresh();
          }
        },
        error: () => {
          clearInterval(timer);
          this.busy.set(false);
          this.error.set('Could not read ingestion status.');
        },
      });
    }, 1000);
  }

  private refresh(): void {
    this.api.listDocuments().subscribe({
      next: (docs) => this.documents.set(docs),
      error: (err) => this.error.set(err?.error?.detail || 'Could not load documents.'),
    });
  }
}
