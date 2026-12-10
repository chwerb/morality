import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import type { BlockInput } from '../../../core/narrative/scene-block.models';
import { SceneDesignerService } from './scene-designer.service';

describe('SceneDesignerService', () => {
  const address = { experienceId: 'experience', sceneId: 'scene' };
  const url = '/api/experiences/experience/scenes/scene';
  let api: SceneDesignerService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(SceneDesignerService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('refreshes graph fields before replacing the scene, without sending response-only fields', async () => {
    const pending = firstValueFrom(
      api.saveScene(address, { title: 'Updated', appearance: { spacing: 0, fontSize: null } }),
    );
    const graphFields = {
      chapterId: 'updated-chapter',
      type: 'REVEAL',
      positionX: 12,
      positionY: -10,
      nextSceneId: 'next',
    };
    http.expectOne({ method: 'GET', url }).flush({
      ...address,
      id: 'scene',
      title: 'Original',
      ...graphFields,
      appearance: { backgroundColor: '#191919', fontSize: 20, spacing: 12 },
    });
    const save = http.expectOne({ method: 'PUT', url });
    expect(save.request.body).toEqual({
      ...graphFields,
      title: 'Updated',
      appearance: { backgroundColor: '#191919', spacing: 0, fontSize: null },
    });
    save.flush({ ...save.request.body, id: 'scene', experienceId: 'experience' });
    expect((await pending).title).toBe('Updated');
  });

  it('reads, creates, replaces, orders and deletes blocks using the nested endpoints', async () => {
    const input: BlockInput = {
      position: 2,
      type: 'IMAGE',
      content: 'A bridge',
      characterId: null,
      mediaAssetId: 'media',
      appearance: null,
    };
    const block = { ...input, id: 'block', sceneId: 'scene' };
    const list = firstValueFrom(api.blocks(address));
    http.expectOne({ method: 'GET', url: url + '/blocks' }).flush([]);
    expect(await list).toEqual([]);

    const create = firstValueFrom(api.saveBlock(address, input));
    const post = http.expectOne({ method: 'POST', url: url + '/blocks' });
    expect(post.request.body).toEqual(input);
    post.flush(block, { status: 201, statusText: 'Created' });
    expect(await create).toEqual(block);

    const replacement = { ...input, mediaAssetId: null };
    const update = firstValueFrom(api.saveBlock(address, replacement, 'block'));
    const put = http.expectOne({ method: 'PUT', url: url + '/blocks/block' });
    expect(put.request.body).toEqual(replacement);
    put.flush({ ...block, ...replacement });
    expect((await update).mediaAssetId).toBeNull();

    const reorder = firstValueFrom(api.reorder(address, ['other', 'block']));
    const order = http.expectOne({ method: 'PUT', url: url + '/blocks/order' });
    expect(order.request.body).toEqual({ ids: ['other', 'block'] });
    order.flush([{ ...block, id: 'other', position: 1 }, block]);
    expect((await reorder).map(({ id }) => id)).toEqual(['other', 'block']);

    const remove = firstValueFrom(api.deleteBlock(address, 'block'));
    http
      .expectOne({ method: 'DELETE', url: url + '/blocks/block' })
      .flush(null, { status: 204, statusText: 'No Content' });
    await remove;
  });
});
