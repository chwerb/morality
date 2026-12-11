import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { NarrativeSession } from '../../core/narrative/narrative-session.service';
import { Player } from './player';

describe('Player', () => {
  const base = '/api/narrative/sessions';
  const first: NarrativeSession = {
    sessionId: 'saved',
    experienceId: 'story',
    versionId: 'version',
    versionNumber: 1,
    title: 'The anthology',
    status: 'IN_PROGRESS',
    startedAt: '2026-12-11T00:00:00Z',
    updatedAt: '2026-12-11T00:00:00Z',
    completedAt: null,
    visitNumber: 1,
    scene: {
      id: 'scene',
      title: 'A decision',
      type: 'DECISION',
      appearance: null,
      blocks: [
        {
          id: 'line',
          sceneId: 'scene',
          type: 'DIALOGUE',
          position: 1,
          content: 'You are not alone.',
          characterId: 'speaker',
          mediaAssetId: null,
          appearance: null,
        },
      ],
      characters: [{ id: 'speaker', name: 'Ari' }],
      choices: [{ id: 'listen', label: 'Listen', position: 1 }],
      canContinue: false,
    },
  };
  const reflection: NarrativeSession = {
    ...first,
    visitNumber: 2,
    scene: {
      ...first.scene,
      id: 'reflection',
      title: 'A moment to reflect',
      type: 'REFLECTION',
      blocks: [],
      choices: [],
      canContinue: true,
    },
  };

  let http: HttpTestingController;
  let params: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  beforeEach(() => {
    params = new BehaviorSubject(convertToParamMap({ sessionId: 'saved' }));
    TestBed.configureTestingModule({
      imports: [Player],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { paramMap: params } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function render(initial = first) {
    const fixture = TestBed.createComponent(Player);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Loading your scene');
    http.expectOne(`${base}/saved`).flush(initial);
    await fixture.whenStable();
    return { fixture, page };
  }

  it('renders only the current visit and locks choices until the server responds', async () => {
    const { fixture, page } = await render();
    expect(page.textContent).toContain('Ari');
    expect(page.textContent).toContain('You are not alone.');
    expect(page.textContent).not.toContain(reflection.scene.title);
    expect(document.activeElement).toBe(page.querySelector('h1'));

    const choice = page.querySelector<HTMLButtonElement>('.choice-btn')!;
    expect(choice.textContent).toContain('Listen');
    choice.click();
    choice.click();

    const action = http.expectOne({ method: 'POST', url: `${base}/saved/advance` });
    expect(action.request.body).toMatchObject({
      visitNumber: 1,
      sceneId: 'scene',
      choiceId: 'listen',
    });
    action.flush(reflection);
    fixture.detectChanges();
    expect(page.textContent).toContain(reflection.scene.title);
    expect(page.textContent).not.toContain('You are not alone.');
    expect(page.querySelector('.choice-btn')).toBeNull();
    expect(page.querySelector('button.btn-primary')?.textContent).toContain('Continue');
  });

  it('refreshes after a stale choice without resending the POST', async () => {
    const { fixture, page } = await render();
    page.querySelector<HTMLButtonElement>('.choice-btn')!.click();
    http.expectOne({ method: 'POST', url: `${base}/saved/advance` }).flush(null, {
      status: 409,
      statusText: 'Conflict',
    });
    fixture.detectChanges();
    expect(page.querySelector('.choice-btn')).toBeNull();
    http.expectOne({ method: 'GET', url: `${base}/saved` }).flush(reflection);
    await fixture.whenStable();
    expect(page.textContent).toContain(reflection.scene.title);
  });

  it('renders an ending and restarts with the new session ID from the server', async () => {
    const { fixture, page } = await render({
      ...first,
      status: 'COMPLETED',
      scene: { ...first.scene, title: 'The ending', type: 'ENDING', choices: [] },
    });
    expect(page.textContent).toContain('The ending');
    expect(page.textContent).toContain('Experience complete');
    expect(page.querySelector('.choice-btn')).toBeNull();

    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const restart = page.querySelector<HTMLButtonElement>('button')!;
    restart.click();
    restart.click();
    http.expectOne({ method: 'POST', url: `${base}/saved/restart` }).flush({
      ...first,
      sessionId: 'new-attempt',
    });
    await fixture.whenStable();
    expect(navigate).toHaveBeenCalledExactlyOnceWith(['/play', 'new-attempt']);
  });

  it('retries a failed read and displays an expired attempt without story content', async () => {
    const fixture = TestBed.createComponent(Player);
    fixture.detectChanges();
    http.expectOne(`${base}/saved`).flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Could not load your scene');
    page.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    http.expectOne(`${base}/saved`).flush(null, { status: 410, statusText: 'Gone' });
    await fixture.whenStable();
    expect(page.textContent).toContain('Attempt expired');
    expect(page.querySelector('app-scene-renderer')).toBeNull();
  });

  it('replaces current story content when the active route changes', async () => {
    const { fixture, page } = await render();
    params.next(convertToParamMap({ sessionId: 'another' }));
    fixture.detectChanges();
    expect(page.textContent).not.toContain(first.scene.title);
    http.expectOne(`${base}/another`).flush({ ...reflection, sessionId: 'another' });
    await fixture.whenStable();
    expect(page.textContent).toContain(reflection.scene.title);
  });

  it('loads a repeated image once and releases its URL on exit', async () => {
    const create = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:http://localhost/image');
    const revoke = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});
    const block = {
      ...first.scene.blocks[0],
      type: 'IMAGE' as const,
      characterId: null,
      mediaAssetId: 'cinematic-image',
      content: 'An empty train platform',
    };
    try {
      const { fixture, page } = await render({
        ...first,
        scene: { ...first.scene, blocks: [block, { ...block, id: 'repeated' }] },
      });
      http
        .expectOne(`${base}/saved/media/cinematic-image/content`)
        .flush(new Blob([], { type: 'image/png' }));
      fixture.detectChanges();
      expect(create).toHaveBeenCalledTimes(1);
      expect(page.querySelectorAll('img')).toHaveLength(2);
      expect(page.querySelector('img')?.alt).toBe(block.content);
      fixture.destroy();
      expect(revoke).toHaveBeenCalledExactlyOnceWith('blob:http://localhost/image');
    } finally {
      create.mockRestore();
      revoke.mockRestore();
    }
  });
});
