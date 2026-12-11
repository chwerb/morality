import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthService } from './core/auth/auth.service';
import { MediaService } from './core/media/media.service';
import { MOCK_EXPERIENCES } from './features/experiences/experience.mock';
import { ExperienceService } from './features/experiences/experience.service';
import {
  MockStudioDataService,
  STUDIO_MOCK_DELAY,
} from './features/studio/services/testing/mock-studio-data';
import { STUDIO_DATA } from './features/studio/services/studio-data';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

describe('Application route integration', () => {
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideHttpClient(),
        // Route composition uses fixtures; app.auth.spec exercises real auth guards.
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
        { provide: MediaService, useValue: { list: () => of([]) } },
        {
          provide: ExperienceService,
          useValue: {
            list: () => of(MOCK_EXPERIENCES),
            getById: (id: string) => of(MOCK_EXPERIENCES.find((entry) => entry.id === id) ?? null),
            filter: () => MOCK_EXPERIENCES,
          },
        },
        provideHttpClientTesting(),
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  function page(): HTMLElement {
    return harness.routeNativeElement!;
  }

  async function expectContent(selector: string, text?: string) {
    await vi.waitFor(() => {
      harness.detectChanges();
      const element = page().querySelector(selector);
      expect(element).not.toBeNull();
      if (text) expect(element!.textContent).toContain(text);
    });
  }

  function expectStudioShell() {
    expect(page().querySelectorAll('.studio-layout')).toHaveLength(1);
    expect(page().querySelector('.public-layout')).toBeNull();
    expect(page().querySelector('.player-layout')).toBeNull();
  }

  it('opens public details from a catalogue card and updates the route parameter', async () => {
    const [lastLight, rootsOfEvil] = MOCK_EXPERIENCES;
    await harness.navigateByUrl('/experiences');
    const explore = '[aria-label="Explore The Roots of Evil"]';
    await expectContent(explore);
    page().querySelector<HTMLButtonElement>(explore)!.click();
    await vi.waitFor(() =>
      expect(TestBed.inject(Router).url).toBe(`/experiences/${rootsOfEvil.id}`),
    );
    await expectContent('h1', 'The Roots of Evil');
    expect(page().querySelectorAll('.public-layout')).toHaveLength(1);
    expect(page().querySelector('.studio-layout')).toBeNull();

    await harness.navigateByUrl(`/experiences/${lastLight.id}`);
    await expectContent('h1', 'The Last Light');
    expect(page().querySelector('.story-meta')?.textContent).toContain('20 minutes');
  });

  it('matches new before experienceId and renders the creation form', async () => {
    await harness.navigateByUrl('/studio/experiences/new');
    await expectContent('h1', 'A new experience');
    await expectContent('app-experience-form');
    expect((page().querySelector('#experience-title') as HTMLInputElement).value).toBe('');
    expect(page().textContent).not.toContain('Experience unavailable');
    expectStudioShell();
  });

  it.each([
    ['/studio/experiences/last-signal', 'app-experience-workspace', 'The Last Signal'],
    ['/studio/experiences/last-signal/edit', 'app-experience-form', 'Edit experience'],
    ['/studio/experiences/last-signal/chapters', 'app-chapter-manager', 'The Last Signal'],
    ['/studio/experiences/last-signal/characters', 'app-character-manager', 'The Last Signal'],
  ])('renders %s inside one Studio shell', async (url, selector, heading) => {
    await harness.navigateByUrl(url);
    await expectContent(selector);
    await expectContent('h1', heading);
    expectStudioShell();
    if (url.endsWith('/edit')) {
      expect((page().querySelector('#experience-title') as HTMLInputElement).value).toBe(
        'The Last Signal',
      );
    }
  });

  it('updates Studio workspace content when experienceId changes', async () => {
    await harness.navigateByUrl('/studio/experiences/last-signal');
    await expectContent('h1', 'The Last Signal');
    await harness.navigateByUrl('/studio/experiences/price-of-silence');
    await expectContent('h1', 'The Price of Silence');
    expect(
      page().querySelector('app-workspace-nav a[href$="/price-of-silence/chapters"]'),
    ).not.toBeNull();
    expectStudioShell();
  });

  it.each(['/studio', '/studio/experiences'])(
    'preserves the dashboard route %s',
    async (url) => {
      await harness.navigateByUrl(url);
      await expectContent('h1', 'Your stories, taking shape.');
      await expectContent('app-experience-card', 'The Last Signal');
      expect(TestBed.inject(Router).url).toBe(url);
      expectStudioShell();
    },
  );

  it('opens the media library inside the Studio shell', async () => {
    await harness.navigateByUrl('/studio/media');
    await expectContent('app-media-library h1', 'Media library');
    await expectContent('app-media-gallery', 'No images in this experience yet.');
    expectStudioShell();
  });

  it('retains the parameterized player route and its separate exit shell', async () => {
    await harness.navigateByUrl('/play/existing-session');
    harness.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne({ method: 'GET', url: '/api/narrative/sessions/existing-session' }).flush({
      sessionId: 'existing-session',
      title: 'The Roots of Evil',
      visitNumber: 1,
      status: 'IN_PROGRESS',
      scene: {
        id: 'opening',
        title: 'The opening scene',
        type: 'NARRATIVE',
        blocks: [],
        characters: [],
        choices: [],
        canContinue: true,
      },
    });
    await expectContent('app-player h1', 'The opening scene');
    http.verify();
    expect(page().querySelectorAll('.player-layout')).toHaveLength(1);
    expect(page().querySelector('.public-layout')).toBeNull();
    expect(page().querySelector('.studio-layout')).toBeNull();
    expect(page().querySelector('.player-header a')?.getAttribute('href')).toBe('/experiences');
    expect(
      TestBed.inject(Router).routerState.snapshot.root.firstChild?.firstChild?.params['sessionId'],
    ).toBe('existing-session');
  });

  it('recovers unknown application paths to the public landing page', async () => {
    await harness.navigateByUrl('/not-a-registered-page');
    await expectContent('h1', 'Question the morality');
    expect(TestBed.inject(Router).url).toBe('/');
    expect(page().querySelectorAll('.public-layout')).toHaveLength(1);
  });
});
