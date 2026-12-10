import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { MediaPickerComponent } from '../../../shared/media-picker/media-picker.component';
import { By } from '@angular/platform-browser';
import type { Scene } from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';
import { STUDIO_DATA } from '../services/studio-data';
import { STUDIO_ROUTES } from '../studio.routes';
import type { SceneBlock } from '../../../core/narrative/scene-block.models';
import { SceneDesignerComponent } from './scene-designer.component';

describe('Scene designer workspace', () => {
  const scene: Scene = {
    id: 'scene',
    experienceId: 'experience',
    title: 'The crossing',
    chapterId: 'chapter',
    type: 'REVEAL',
    positionX: 0,
    positionY: 0,
    nextSceneId: null,
    appearance: null,
  };
  const experience: StudioExperience = {
    id: 'experience',
    title: 'A promise',
    status: 'draft',
    updatedAt: '',
    theme: '',
    summary: '',
    description: '',
    estimatedMinutes: null,
    chapterCount: 1,
    characterCount: 1,
    sceneCount: 1,
    characters: [{ id: 'noor', name: 'Noor', description: '', role: null }],
    chapters: [{ id: 'chapter', title: 'Chapter I', description: '', sceneCount: 1, position: 1 }],
  };
  const url = '/api/experiences/experience/scenes/scene';
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  const dialogPrototype = HTMLDialogElement.prototype;
  const dialogMethods = ['showModal', 'close'] as const;
  const originalDialogMethods = dialogMethods.map((name) =>
    Object.getOwnPropertyDescriptor(dialogPrototype, name),
  );

  beforeAll(() => {
    // jsdom does not implement native modal rendering.
    Object.defineProperty(dialogPrototype, 'showModal', {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.setAttribute('open', '');
      },
    });
    Object.defineProperty(dialogPrototype, 'close', {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.removeAttribute('open');
      },
    });
  });

  afterAll(() => {
    dialogMethods.forEach((name, index) => {
      const original = originalDialogMethods[index];
      if (original) Object.defineProperty(dialogPrototype, name, original);
      else Reflect.deleteProperty(dialogPrototype, name);
    });
  });

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'studio', children: STUDIO_ROUTES }]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: STUDIO_DATA, useValue: { getExperience: () => of(experience) } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(
      '/studio/experiences/experience/scenes/scene',
      SceneDesignerComponent,
    );
  });

  afterEach(() => http.verify());

  function fill(selector: string, value: string, event = 'input') {
    const field = harness.routeNativeElement!.querySelector<HTMLInputElement>(selector)!;
    field.value = value;
    field.dispatchEvent(new Event(event, { bubbles: true }));
    harness.detectChanges();
  }

  function click(name: string) {
    const button = [...harness.routeNativeElement!.querySelectorAll('button')].find(
      (button) => button.textContent?.trim().replace(/\s+/g, ' ') === name,
    )!;
    button.click();
    harness.detectChanges();
  }

  function load(blocks: SceneBlock[] = []) {
    http.expectOne(url).flush(scene);
    http.expectOne(url + '/blocks').flush(blocks);
    harness.detectChanges();
  }

  it('opens the Studio child route, previews a draft, and retains it after a failed save', () => {
    expect(harness.routeNativeElement!.textContent).toContain('Opening scene');
    load();
    click('+ dialogue');
    fill('[formControlName="content"]', 'Will you wait?');
    fill('[formControlName="characterId"]', 'noor', 'change');
    expect(
      harness.routeNativeElement!.querySelector('app-scene-renderer .dialogue')?.textContent,
    ).toContain('Noor');
    click('Save block');
    const first = http.expectOne({ method: 'POST', url: url + '/blocks' });
    expect(first.request.body.characterId).toBe('noor');
    first.flush({}, { status: 409, statusText: 'Conflict' });
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')?.textContent).toContain(
      'conflicts',
    );
    expect(harness.routeNativeElement!.querySelector('textarea')?.value).toBe('Will you wait?');
    click('Save block');
    const retry = http.expectOne({ method: 'POST', url: url + '/blocks' });
    retry.flush({ ...retry.request.body, id: 'dialogue', sceneId: 'scene' });
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('.block-list')?.textContent).toContain(
      'dialogue',
    );
    expect(harness.routeNativeElement!.querySelector('textarea')).toBeNull();
  });

  it('rejects invalid scene appearance and offers a retry after a failed load', () => {
    http.expectOne(url).flush({}, { status: 404, statusText: 'Not Found' });
    http.expectOne({ url: url + '/blocks' });
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')?.textContent).toContain(
      'not be found',
    );
    click('Try again');
    load();
    fill('[formControlName="textColor"]', 'red');
    click('Save scene');
    http.expectNone((request) => request.method === 'PUT');
    expect(harness.routeNativeElement!.querySelector('.form-error')?.textContent).toContain(
      '#RRGGBB',
    );
  });

  it('uses the shared picker and saves image IDs, not protected URLs', () => {
    const createUrl = vi
      .spyOn(URL, 'createObjectURL')
      .mockReturnValue('blob:https://example.test/image');
    const revokeUrl = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    load();
    click('+ image');
    click('Choose image');
    const picker: MediaPickerComponent = harness.routeDebugElement!.query(
      By.directive(MediaPickerComponent),
    ).componentInstance;
    expect(picker.experienceId).toBe('experience');
    const listing = http.expectOne('/api/experiences/experience/media');
    listing.flush([]);
    picker.mediaSelected.emit({
      id: 'bridge',
      experienceId: 'experience',
      originalFilename: 'bridge.png',
      contentType: 'image/png',
      size: 1,
      createdAt: '',
      contentUrl: '/api/protected',
    });
    harness.detectChanges();
    http
      .expectOne('/api/experiences/experience/media/bridge/content')
      .flush(new Blob(['image'], { type: 'image/png' }));
    fill('[formControlName="content"]', 'A bridge');
    const image = harness.routeNativeElement!.querySelector('app-scene-renderer img');
    expect(image?.getAttribute('src')).toBe('blob:https://example.test/image');
    expect(image?.getAttribute('alt')).toBe('A bridge');
    click('Save block');
    const save = http.expectOne({ method: 'POST', url: url + '/blocks' });
    expect(save.request.body).toEqual({
      type: 'IMAGE',
      position: 1,
      content: 'A bridge',
      characterId: null,
      mediaAssetId: 'bridge',
      appearance: null,
    });
    save.flush({ ...save.request.body, id: 'image', sceneId: 'scene' });
    harness.detectChanges();
    expect(createUrl).toHaveBeenCalledTimes(1);
    harness.fixture.destroy();
    expect(revokeUrl).toHaveBeenCalledWith('blob:https://example.test/image');
    createUrl.mockRestore();
    revokeUrl.mockRestore();
  });

  it('saves only intentional appearance changes on top of the latest scene', () => {
    http.expectOne(url).flush({ ...scene, appearance: { textColor: '#ABCDEF', spacing: 12 } });
    http.expectOne(url + '/blocks').flush([]);
    harness.detectChanges();
    fill('[formControlName="textColor"]', '');
    click('Save scene');
    http.expectOne({ method: 'GET', url }).flush({
      ...scene,
      title: 'Fresh title',
      positionX: 20,
      appearance: { textColor: '#ABCDEF', spacing: 28 },
    });
    const save = http.expectOne({ method: 'PUT', url });
    expect(save.request.body).toMatchObject({
      title: 'Fresh title',
      positionX: 20,
      appearance: { textColor: null, spacing: 28 },
    });
    save.flush({ ...scene, ...save.request.body });
  });

  it('edits a saved block, uses atomic reorder, and deletes only after confirmation', () => {
    const block: SceneBlock = {
      id: 'title',
      sceneId: 'scene',
      type: 'TITLE',
      content: 'Old title',
      position: 3,
      appearance: null,
      characterId: null,
      mediaAssetId: null,
    };
    const divider: SceneBlock = {
      ...block,
      type: 'DIVIDER',
      id: 'divider',
      content: null,
      position: 9,
    };
    load([block, divider]);
    function clickLabel(label: string) {
      harness
        .routeNativeElement!.querySelector<HTMLButtonElement>(`[aria-label="${label}"]`)!
        .click();
      harness.detectChanges();
    }
    clickLabel('Edit title block 1');
    fill('[formControlName="content"]', 'New title');
    expect(harness.routeNativeElement!.querySelector('app-scene-renderer h2')?.textContent).toBe(
      'New title',
    );
    click('Save block');
    const edit = http.expectOne({ method: 'PUT', url: url + '/blocks/title' });
    expect(edit.request.body).toEqual({
      type: 'TITLE',
      content: 'New title',
      position: 3,
      appearance: null,
      characterId: null,
      mediaAssetId: null,
    });
    edit.flush({ ...block, content: 'New title' });
    harness.detectChanges();

    clickLabel('Move block 2 up');
    const order = http.expectOne({ method: 'PUT', url: url + '/blocks/order' });
    expect(order.request.body).toEqual({ ids: ['divider', 'title'] });
    order.flush([
      { ...divider, position: 1 },
      { ...block, content: 'New title', position: 2 },
    ]);
    harness.detectChanges();
    expect(
      harness.routeNativeElement!.querySelector('app-scene-renderer .block > *')?.tagName,
    ).toBe('HR');

    clickLabel('Remove block 1');
    http.expectNone({ method: 'DELETE', url: url + '/blocks/divider' });
    click('Remove');
    http.expectOne({ method: 'DELETE', url: url + '/blocks/divider' }).flush(null, {
      status: 204,
      statusText: 'No Content',
    });
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('app-scene-renderer hr')).toBeNull();
  });
});
