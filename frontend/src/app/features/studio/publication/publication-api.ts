import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { API_BASE_URL } from '../../../core/auth/auth.config';

export interface VersionInfo {
  versionId: string;
  versionNumber: number;
  publishedAt: string;
}

export interface PublicationStatus {
  experienceId: string;
  status: 'DRAFT' | 'PUBLISHED';
  latestVersion: VersionInfo | null;
}

@Injectable({ providedIn: 'root' })
export class PublicationApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL).replace(/\/$/, '');

  status(id: string) {
    return this.http.get<PublicationStatus>(this.url(id));
  }

  publish(id: string) {
    return this.http.post<VersionInfo>(this.url(id), null);
  }

  private url(id: string) {
    return `${this.base}/experiences/${encodeURIComponent(id)}/publication`;
  }
}
