import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  DocumentResponse,
  IngestAcceptedResponse,
  JobResponse,
  MeResponse,
  QaResponse,
  TriageResponse,
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly base = environment.apiBaseUrl;

  constructor(private readonly http: HttpClient) {}

  me(): Observable<MeResponse> {
    return this.http.get<MeResponse>(`${this.base}/me`);
  }

  ask(question: string, product = 'billing'): Observable<QaResponse> {
    return this.http.post<QaResponse>(`${this.base}/qa`, { question, product });
  }

  triage(subject: string, body: string, product = 'billing'): Observable<TriageResponse> {
    return this.http.post<TriageResponse>(`${this.base}/triage`, { subject, body, product });
  }

  listDocuments(): Observable<DocumentResponse[]> {
    return this.http.get<DocumentResponse[]>(`${this.base}/documents`);
  }

  upload(file: File, title: string, product = 'billing'): Observable<IngestAcceptedResponse> {
    const data = new FormData();
    data.append('file', file);
    data.append('title', title);
    data.append('product', product);
    return this.http.post<IngestAcceptedResponse>(`${this.base}/documents`, data);
  }

  job(id: string): Observable<JobResponse> {
    return this.http.get<JobResponse>(`${this.base}/ingestion-jobs/${id}`);
  }

  reindex(id: string): Observable<IngestAcceptedResponse> {
    return this.http.post<IngestAcceptedResponse>(`${this.base}/documents/${id}/reindex`, {});
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/documents/${id}`);
  }
}
