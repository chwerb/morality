import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { API_BASE_URL } from '../auth/auth.config';
import type { SceneBlock } from './scene-block.models';
import type { Appearance, SceneType } from '../../features/studio/models/story-builder.models';

export interface NarrativeHistoryEntry {
  sessionId: string;
  experienceId: string;
  versionId: string;
  versionNumber: number;
  title: string;
  status: 'IN_PROGRESS' | 'COMPLETED';
  startedAt: string;
  updatedAt: string;
  completedAt: string | null;
}

export interface NarrativeSession extends NarrativeHistoryEntry {
  visitNumber: number;
  scene: {
    id: string;
    title: string;
    type: SceneType;
    appearance: Appearance | null;
    blocks: SceneBlock[];
    characters: { id: string; name: string }[];
    choices: { id: string; label: string; position: number }[];
    canContinue: boolean;
  };
}

@Injectable({ providedIn: 'root' })
export class NarrativeSessionService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL).replace(/\/+$/, '')}/narrative/sessions`;

  start(experienceId: string) {
    return this.http.post<NarrativeSession>(this.url, { experienceId });
  }

  history() {
    return this.http.get<NarrativeHistoryEntry[]>(this.url);
  }

  current(sessionId: string) {
    return this.http.get<NarrativeSession>(this.sessionUrl(sessionId));
  }

  advance(session: NarrativeSession, choiceId?: string) {
    return this.http.post<NarrativeSession>(`${this.sessionUrl(session.sessionId)}/advance`, {
      visitNumber: session.visitNumber,
      sceneId: session.scene.id,
      choiceId,
    });
  }

  restart(sessionId: string) {
    return this.http.post<NarrativeSession>(`${this.sessionUrl(sessionId)}/restart`, null);
  }

  image(sessionId: string, mediaId: string) {
    return this.http.get(
      `${this.sessionUrl(sessionId)}/media/${encodeURIComponent(mediaId)}/content`,
      { responseType: 'blob' },
    );
  }

  private sessionUrl(sessionId: string) {
    return `${this.url}/${encodeURIComponent(sessionId)}`;
  }
}
