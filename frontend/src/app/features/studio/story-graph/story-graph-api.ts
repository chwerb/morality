import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { API_BASE_URL } from '../../../core/auth/auth.config';

import {
  Choice,
  ChoiceRequest,
  GraphValidation,
  Scene,
  SceneRequest,
  StoryGraphResponse,
} from '../models/story-builder.models';

@Injectable({ providedIn: 'root' })
export class StoryGraphApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${inject(API_BASE_URL).replace(/\/$/, '')}/experiences`;

  graph(experienceId: string) {
    return this.http.get<StoryGraphResponse>(this.graphUrl(experienceId));
  }

  validate(experienceId: string) {
    return this.http.post<GraphValidation>(`${this.graphUrl(experienceId)}/validate`, null);
  }

  setStart(experienceId: string, startSceneId: string | null) {
    return this.http.put<{ startSceneId: string | null }>(
      `${this.graphUrl(experienceId)}/start-scene`,
      { startSceneId },
    );
  }

  scene(experienceId: string, sceneId: string) {
    return this.http.get<Scene>(this.sceneUrl(experienceId, sceneId));
  }

  saveScene(experienceId: string, input: SceneRequest, sceneId?: string) {
    return sceneId
      ? this.http.put<Scene>(this.sceneUrl(experienceId, sceneId), input)
      : this.http.post<Scene>(this.sceneUrl(experienceId), input);
  }

  deleteScene(experienceId: string, sceneId: string) {
    return this.http.delete<void>(this.sceneUrl(experienceId, sceneId));
  }

  saveChoice(experienceId: string, sceneId: string, input: ChoiceRequest, choiceId?: string) {
    const url = this.choicesUrl(experienceId, sceneId);
    return choiceId
      ? this.http.put<Choice>(`${url}/${encodeURIComponent(choiceId)}`, input)
      : this.http.post<Choice>(url, input);
  }

  deleteChoice(experienceId: string, sceneId: string, choiceId: string) {
    return this.http.delete<void>(
      `${this.choicesUrl(experienceId, sceneId)}/${encodeURIComponent(choiceId)}`,
    );
  }

  reorderChoices(experienceId: string, sceneId: string, ids: string[]) {
    return this.http.put<Choice[]>(`${this.choicesUrl(experienceId, sceneId)}/order`, { ids });
  }

  private graphUrl(experienceId: string) {
    return `${this.base}/${encodeURIComponent(experienceId)}/story-graph`;
  }

  private sceneUrl(experienceId: string, sceneId?: string) {
    const url = `${this.base}/${encodeURIComponent(experienceId)}/scenes`;
    return sceneId ? `${url}/${encodeURIComponent(sceneId)}` : url;
  }

  private choicesUrl(experienceId: string, sceneId: string) {
    return `${this.sceneUrl(experienceId, sceneId)}/choices`;
  }
}
