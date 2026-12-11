import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { STUDIO_DATA } from '../services/studio-data';
import { STUDIO_ROUTES } from '../studio.routes';
import type { Scene, StoryGraphResponse } from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';
import { PublicationPage } from './publication-page';
import type { VersionInfo } from './publication-api';

describe('Studio publication page', () => {
  const base = '/api/experiences/story';
  const url = '/studio/experiences/story/publishing';
  const scene: Scene = {
    id: 'start',
    experienceId: 'story',
    chapterId: 'chapter',
    title: 'First scene',
    type: 'NARRATIVE',
    positionX: 0,
    positionY: 0,
    appearance: null,
    nextSceneId: 'end',
  };
  const graph: StoryGraphResponse = {
    experienceId: 'story',
    blocks: [
      {
        id: 'text',
        sceneId: 'start',
        type: 'TEXT',
        position: 0,
        content: 'Draft-only line',
        characterId: null,
        mediaAssetId: null,
        appearance: null,
      },
    ],
    startSceneId: 'start',
    choices: [],
    scenes: [
      scene,
      { ...scene, id: 'end', title: 'Final scene', type: 'ENDING', nextSceneId: null },
    ],
  };
  const experience: StudioExperience = {
    id: 'story',
    title: 'The story',
    status: 'draft',
    chapters: [],
    characters: [],
    chapterCount: 0,
    characterCount: 0,
    sceneCount: 2,
    updatedAt: '',
    summary: 'Summary',
    description: 'Description',
    theme: 'Theme',
    estimatedMinutes: 5,
  };
  const release = { versionId: 'version', versionNumber: 1, publishedAt: '2026-12-10T12:00:00Z' };
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  const text = () => harness.routeNativeElement!.textContent;
  const button = (label: string) =>
    [...harness.routeNativeElement!.querySelectorAll('button')].find(
      (element) => element.textContent?.trim() === label,
    )!;
  const click = (label: string) => {
    button(label).click();
    harness.detectChanges();
  };
  const publication = (method: string) => http.expectOne({ method, url: base + '/publication' });

  const dialogMethods = Object.getOwnPropertyDescriptors(HTMLDialogElement.prototype);
  beforeAll(() => {
    for (const method of ['showModal', 'close']) {
      Object.defineProperty(HTMLDialogElement.prototype, method, {
        configurable: true,
        value(this: HTMLDialogElement) {
          this.toggleAttribute('open', method === 'showModal');
        },
      });
    }
  });
  afterAll(() => {
    for (const method of ['showModal', 'close'] as const) {
      if (dialogMethods[method])
        Object.defineProperty(HTMLDialogElement.prototype, method, dialogMethods[method]);
      else Reflect.deleteProperty(HTMLDialogElement.prototype, method);
    }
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
    harness = await RouterTestingHarness.create();
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  function readDraft(
    latestVersion: VersionInfo | null = null,
    respond = (request: TestRequest) =>
      request.flush({
        experienceId: 'story',
        status: latestVersion ? 'PUBLISHED' : 'DRAFT',
        latestVersion,
      }),
  ) {
    http
      .expectOne({ method: 'POST', url: base + '/story-graph/validate' })
      .flush({ ready: true, issues: [] });
    respond(publication('GET'));
    http.expectOne(base + '/story-graph').flush(graph);
    harness.detectChanges();
  }

  it('requires confirmation, prevents a duplicate pending submission and can republish after review', async () => {
    await harness.navigateByUrl(url, PublicationPage);
    expect(text()).toContain('Checking the saved draft');
    readDraft();
    expect(text()).toContain('No public version yet');
    click('Publish experience');
    click('Cancel');
    http.expectNone({ method: 'POST', url: base + '/publication' });
    click('Publish experience');
    click('Publish');
    const first = publication('POST');
    expect(button('Publishing…').disabled).toBe(true);
    click('Publishing…');
    http.expectNone({ method: 'POST', url: base + '/publication' });
    first.flush(release, { status: 201, statusText: 'Created' });
    harness.detectChanges();
    expect(text()).toContain('Version 1 is now public');
    expect(button('Publish new version').disabled).toBe(true);
    click('Refresh checks and status');
    readDraft(release);
    expect(text()).toContain('Edits stay private');
    click('Publish new version');
    click('Publish');
    publication('POST').flush({ ...release, versionId: 'version-2', versionNumber: 2 });
    harness.detectChanges();
    expect(text()).toContain('Version 2 is now public');
  });

  it('shows authoritative publish-time validation and links to the affected draft scene', async () => {
    await harness.navigateByUrl(url, PublicationPage);
    readDraft();
    click('Publish experience');
    click('Publish');
    publication('POST').flush(
      {
        ready: false,
        issues: [
          {
            code: 'INVALID_MEDIA_REFERENCE',
            sceneId: 'start',
            relatedId: 'block',
            message: 'Replace the invalid image.',
          },
          {
            code: 'MISSING_NEXT_SCENE',
            sceneId: 'start',
            relatedId: null,
            message: 'Connect the next scene.',
          },
        ],
      },
      { status: 422, statusText: 'Unprocessable Content' },
    );
    harness.detectChanges();
    expect(text()).toContain('Nothing was published');
    expect(text()).toContain('Replace the invalid image.');
    expect(button('Publish experience').disabled).toBe(true);
    const anchors = [...harness.routeNativeElement!.querySelectorAll('a')];
    expect(
      anchors
        .find((a) => a.textContent?.trim() === 'Edit affected scene content')
        ?.getAttribute('href'),
    ).toBe('/studio/experiences/story/scenes/start');
    const graphLink = anchors.find(
      (a) => a.textContent?.trim() === 'Open affected scene in Story graph',
    )!;
    await harness.navigateByUrl(graphLink.getAttribute('href')!);
    http.expectOne(base + '/story-graph').flush(graph);
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector<HTMLInputElement>('#graph-title')?.value).toBe(
      'First scene',
    );
  });

  it('keeps an existing version visible on conflict and requires a fresh status read', async () => {
    await harness.navigateByUrl(url, PublicationPage);
    readDraft(release);
    click('Publish new version');
    click('Publish');
    publication('POST').flush(
      { detail: 'Concurrent write.' },
      { status: 409, statusText: 'Conflict' },
    );
    harness.detectChanges();
    expect(text()).toContain('Publication conflict. Concurrent write.');
    expect(text()).toContain('Version 1');
    expect(button('Publish new version').disabled).toBe(true);
  });

  it('previews private scenes without publication or session writes when publication API is absent', async () => {
    await harness.navigateByUrl(url, PublicationPage);
    readDraft(null, (request) => request.flush({}, { status: 404, statusText: 'Not Found' }));
    expect(button('Publish experience').disabled).toBe(true);
    click('Preview draft');
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('app-scene-renderer')?.textContent).toContain(
      'Draft-only line',
    );
    click('Continue');
    harness.detectChanges();
    expect(text()).toContain('End of this path.');
    http.expectNone((request) => request.method === 'POST');
  });
});
