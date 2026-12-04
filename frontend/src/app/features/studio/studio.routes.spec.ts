import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { StudioLayout } from '../../layouts/studio-layout/studio-layout';
import { AuthService } from '../../core/auth/auth.service';
import { ChapterManager } from './chapters/chapter-manager';
import { CharacterManager } from './characters/character-manager';
import { ChapterForm } from './components/chapter-form';
import { CharacterForm } from './components/character-form';
import { ExperienceForm } from './components/experience-form';
import { MockStudioDataService, STUDIO_MOCK_DELAY } from './services/testing/mock-studio-data';
import { STUDIO_DATA } from './services/studio-data';
import { STUDIO_ROUTES } from './studio.routes';
import { ExperienceWorkspace } from './workspace/experience-workspace';
import { ExperienceEditor } from './workspace/experience-editor';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';
import { StudioExperience } from './models/studio.models';

describe('Studio route integration', () => {
  let harness: RouterTestingHarness;
  const originalShowModal = Object.getOwnPropertyDescriptor(
    HTMLDialogElement.prototype,
    'showModal',
  );
  const originalClose = Object.getOwnPropertyDescriptor(HTMLDialogElement.prototype, 'close');
  beforeAll(() => {
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.setAttribute('open', '');
      },
    });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.removeAttribute('open');
      },
    });
  });
  afterAll(() => {
    if (originalShowModal)
      Object.defineProperty(HTMLDialogElement.prototype, 'showModal', originalShowModal);
    else delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).showModal;
    if (originalClose) Object.defineProperty(HTMLDialogElement.prototype, 'close', originalClose);
    else delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).close;
  });
  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'studio', component: StudioLayout, children: STUDIO_ROUTES }]),
        {
          provide: AuthService,
          useValue: {
            ensureSession: () => of(true),
            account: signal({
              id: 'writer',
              displayName: 'Writer',
              email: 'writer@example.com',
              role: 'WRITER',
            }),
            logout: vi.fn(),
          },
        },
        { provide: STUDIO_MOCK_DELAY, useValue: 0 },
        { provide: STUDIO_DATA, useExisting: MockStudioDataService },
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  function page<T>(type: new (...args: any[]) => T): T {
    return harness.fixture.debugElement.query(By.directive(type)).componentInstance;
  }
  async function loaded(
    type:
      | typeof ExperienceWorkspace
      | typeof ChapterManager
      | typeof CharacterManager
      | typeof ExperienceEditor,
  ) {
    await vi.waitFor(() =>
      expect(page<{ state: { loading: () => boolean } }>(type).state.loading()).toBe(false),
    );
    harness.detectChanges();
  }
  function submit() {
    harness
      .routeNativeElement!.querySelector('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    harness.detectChanges();
  }
  function button(label: string): HTMLButtonElement {
    return [...harness.routeNativeElement!.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === label,
    )!;
  }

  it('creates an experience, navigates to its workspace and edits it', async () => {
    await harness.navigateByUrl('/studio/experiences/new');
    await loaded(ExperienceEditor);
    page(ExperienceForm).form.setValue({
      title: 'A new promise',
      summary: 'A stranger asks for a difficult favour.',
      description: '',
      theme: 'Care & duty',
      estimatedMinutes: 12,
    });
    submit();
    await vi.waitFor(() =>
      expect(TestBed.inject(Router).url).toMatch(/\/studio\/experiences\/experience-/),
    );
    await loaded(ExperienceWorkspace);
    const id = page(ExperienceWorkspace).state.experience()!.id;
    expect(harness.routeNativeElement!.textContent).toContain('A new promise');
    await harness.navigateByUrl(`/studio/experiences/${id}/edit`);
    await loaded(ExperienceEditor);
    page(ExperienceForm).form.controls.title.setValue('An edited promise');
    submit();
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe(`/studio/experiences/${id}`));
    await loaded(ExperienceWorkspace);
    expect(harness.routeNativeElement!.textContent).toContain('An edited promise');
  });

  it('adds, edits, reorders and removes an empty chapter through the page controls', async () => {
    await harness.navigateByUrl('/studio/experiences/last-signal/chapters');
    await loaded(ChapterManager);
    const manager = page(ChapterManager);
    expect(
      harness
        .routeNativeElement!.querySelector('[aria-label="Remove The arrival"]')
        ?.hasAttribute('disabled'),
    ).toBe(true);
    button('+ Add chapter').click();
    harness.detectChanges();
    page(ChapterForm).form.setValue({ title: 'A new ending', description: 'The final response.' });
    submit();
    await vi.waitFor(() => expect(manager.state.experience()?.chapterCount).toBe(3));
    harness.detectChanges();
    (
      harness.routeNativeElement!.querySelector(
        '[aria-label="Edit A new ending"]',
      ) as HTMLButtonElement
    ).click();
    harness.detectChanges();
    page(ChapterForm).form.controls.title.setValue('An open ending');
    submit();
    await vi.waitFor(() =>
      expect(manager.state.experience()?.chapters[2].title).toBe('An open ending'),
    );
    harness.detectChanges();
    (
      harness.routeNativeElement!.querySelector(
        '[aria-label="Move An open ending up"]',
      ) as HTMLButtonElement
    ).click();
    await vi.waitFor(() =>
      expect(manager.state.experience()?.chapters[1].title).toBe('An open ending'),
    );
    harness.detectChanges();
    (
      harness.routeNativeElement!.querySelector(
        '[aria-label="Remove An open ending"]',
      ) as HTMLButtonElement
    ).click();
    harness.detectChanges();
    button('Keep chapter').click();
    harness.detectChanges();
    expect(manager.state.experience()?.chapterCount).toBe(3);
    (
      harness.routeNativeElement!.querySelector(
        '[aria-label="Remove An open ending"]',
      ) as HTMLButtonElement
    ).click();
    harness.detectChanges();
    button('Remove chapter').click();
    await vi.waitFor(() => expect(manager.state.experience()?.chapterCount).toBe(2));
    expect(manager.state.experience()?.sceneCount).toBe(4);
  });

  it('creates and edits characters and keeps input after a failed save', async () => {
    await harness.navigateByUrl('/studio/experiences/price-of-silence/characters');
    await loaded(CharacterManager);
    const manager = page(CharacterManager);
    expect(harness.routeNativeElement!.textContent).toContain('Who will tell this story?');
    button('+ New character').click();
    harness.detectChanges();
    const service = TestBed.inject(MockStudioDataService);
    vi.spyOn(service, 'createCharacter').mockReturnValueOnce(
      throwError(() => new Error('offline')),
    );
    page(CharacterForm).form.setValue({
      name: 'Noor',
      role: 'supporting',
      description: 'A friend who has kept a secret for years.',
    });
    submit();
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')).toBeTruthy();
    expect(page(CharacterForm).form.controls.name.value).toBe('Noor');
    submit();
    await vi.waitFor(() => expect(manager.state.experience()?.characterCount).toBe(1));
    harness.detectChanges();
    button('Edit character').click();
    harness.detectChanges();
    page(CharacterForm).form.controls.role.setValue('protagonist');
    submit();
    await vi.waitFor(() =>
      expect(manager.state.experience()?.characters[0].role).toBe('protagonist'),
    );
  });

  it('loads a new experience when the parameter changes and clears an open editor', async () => {
    await harness.navigateByUrl('/studio/experiences/last-signal/characters');
    await loaded(CharacterManager);
    button('+ New character').click();
    harness.detectChanges();
    await harness.navigateByUrl('/studio/experiences/price-of-silence/characters');
    await loaded(CharacterManager);
    expect(page(CharacterManager).state.experience()?.id).toBe('price-of-silence');
    expect(harness.routeNativeElement!.querySelector('app-character-form')).toBeNull();
  });

  it('handles missing experiences and retries reads without losing the route', async () => {
    await harness.navigateByUrl('/studio/experiences/missing');
    await loaded(ExperienceWorkspace);
    expect(harness.routeNativeElement!.textContent).toContain(
      'This experience could not be found.',
    );
    button('Try again').click();
    await loaded(ExperienceWorkspace);
    expect(TestBed.inject(Router).url).toBe('/studio/experiences/missing');
  });

  it('ignores a late save response after navigating to another experience', async () => {
    await harness.navigateByUrl('/studio/experiences/last-signal/characters');
    await loaded(CharacterManager);
    const manager = page(CharacterManager);
    const oldExperience = manager.state.experience()!;
    const pending = new Subject<StudioExperience>();
    vi.spyOn(TestBed.inject(MockStudioDataService), 'createCharacter').mockReturnValueOnce(pending);
    manager.open(null);
    manager.save({
      name: 'Noor',
      role: 'supporting',
      description: 'A traveller with a difficult promise.',
    });
    expect(manager.state.busy()).toBe(true);
    await harness.navigateByUrl('/studio/experiences/price-of-silence/characters');
    await loaded(CharacterManager);
    pending.next(oldExperience);
    pending.complete();
    expect(page(CharacterManager).state.busy()).toBe(false);
    expect(page(CharacterManager).state.experience()?.id).toBe('price-of-silence');
    expect(page(CharacterManager).state.notice()).toBe('');
  });

  it('shows dashboard changes after navigating back from an updated workspace', async () => {
    const service = TestBed.inject(MockStudioDataService);
    const experience = await firstValueFrom(service.getExperience('last-signal'));
    await firstValueFrom(
      service.updateExperience(experience.id, {
        ...experience,
        estimatedMinutes: experience.estimatedMinutes!,
        title: 'The updated signal',
      }),
    );
    await harness.navigateByUrl('/studio/experiences');
    await vi.waitFor(() => {
      harness.detectChanges();
      expect(harness.routeNativeElement!.textContent).toContain('The updated signal');
    });
  });
});
