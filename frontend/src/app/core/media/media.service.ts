import { HttpClient, HttpEvent } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../auth/auth.config';

export interface MediaAsset {
  id: string;
  experienceId: string;
  originalFilename: string;
  contentType: string;
  size: number;
  createdAt: string;
  contentUrl: string;
}

@Injectable({ providedIn: 'root' })
export class MediaService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL).replace(/\/$/, '');

  list(experienceId: string): Observable<MediaAsset[]> {
    return this.http.get<MediaAsset[]>(this.collection(experienceId));
  }

  upload(experienceId: string, file: File): Observable<HttpEvent<MediaAsset>> {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<MediaAsset>(this.collection(experienceId), body, {
      observe: 'events',
      reportUploadProgress: true,
    });
  }

  content(experienceId: string, mediaId: string): Observable<Blob> {
    return this.http.get(`${this.asset(experienceId, mediaId)}/content`, { responseType: 'blob' });
  }

  delete(experienceId: string, mediaId: string): Observable<void> {
    return this.http.delete<void>(this.asset(experienceId, mediaId));
  }

  private collection(experienceId: string): string {
    return `${this.base}/experiences/${encodeURIComponent(experienceId)}/media`;
  }

  private asset(experienceId: string, mediaId: string): string {
    return `${this.collection(experienceId)}/${encodeURIComponent(mediaId)}`;
  }
}
