import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { switchMap } from 'rxjs';
import { API_BASE_URL } from '../../../core/auth/auth.config';
import type { Appearance, Scene, SceneRequest } from '../models/story-builder.models';
import type { BlockInput, SceneBlock } from '../../../core/narrative/scene-block.models';

export interface SceneAddress {
  experienceId: string;
  sceneId: string;
}

@Injectable({ providedIn: 'root' })
export class SceneDesignerService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL).replace(/\/$/, '');

  scene(address: SceneAddress) {
    return this.http.get<Scene>(this.url(address));
  }

  saveScene(address: SceneAddress, title: string, appearance: Appearance | null) {
    // The API has no PATCH or revision token. Refresh graph-owned fields before the full PUT.
    return this.scene(address).pipe(
      switchMap(({ chapterId, type, positionX, positionY, nextSceneId }) => {
        const input: SceneRequest = {
          chapterId,
          title,
          type,
          positionX,
          positionY,
          nextSceneId,
          appearance,
        };
        return this.http.put<Scene>(this.url(address), input);
      }),
    );
  }

  blocks(address: SceneAddress) {
    return this.http.get<SceneBlock[]>(this.blocksUrl(address));
  }

  saveBlock(address: SceneAddress, input: BlockInput, id?: string) {
    const url = this.blocksUrl(address);
    return id === undefined
      ? this.http.post<SceneBlock>(url, input)
      : this.http.put<SceneBlock>(`${url}/${encodeURIComponent(id)}`, input);
  }

  deleteBlock(address: SceneAddress, id: string) {
    return this.http.delete<void>(`${this.blocksUrl(address)}/${encodeURIComponent(id)}`);
  }

  reorder(address: SceneAddress, ids: string[]) {
    return this.http.put<SceneBlock[]>(`${this.blocksUrl(address)}/order`, { ids });
  }

  private url({ experienceId, sceneId }: SceneAddress) {
    return `${this.base}/experiences/${encodeURIComponent(experienceId)}/scenes/${encodeURIComponent(sceneId)}`;
  }

  private blocksUrl(address: SceneAddress) {
    return `${this.url(address)}/blocks`;
  }
}
