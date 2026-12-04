import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { CharacterManager } from '../characters/character-manager';
import { Dashboard } from '../dashboard/dashboard';
import { ExperienceEditor } from '../workspace/experience-editor';
import { CharacterForm } from './character-form';
import { ExperienceForm } from './experience-form';

@Component({ template: 'Saved experience workspace' })
class SavedWorkspace {}

describe('Studio components with the production HTTP repository', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  const metadata = {
    title: 'A difficult promise',
    summary: 'A visitor asks for one last favour.',
    description: 'The beginning of a branching narrative.',
    theme: 'Duty and care',
    estimatedMinutes: 12,
  };
  const response = {
    ...metadata,
    id: '42',
    status: 'DRAFT',
    updatedAt: '2026-12-04T10:00:00Z',
    chapterCount: 0,
    characterCount: 0,
    sceneCount: null,
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'studio/experiences', component: Dashboard },
          { path: 'studio/experiences/new', component: ExperienceEditor },
          { path: 'studio/experiences/:experienceId/characters', component: CharacterManager },
          { path: 'studio/experiences/:experienceId', component: SavedWorkspace },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });
  afterEach(() => http.verify());

  function page<T>(type: new (...args: any[]) => T): T {
    return harness.fixture.debugElement.query(By.directive(type)).componentInstance;
  }
  function submit() {
    harness
      .routeNativeElement!.querySelector('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    harness.detectChanges();
  }
  function retry() {
    [...harness.routeNativeElement!.querySelectorAll('button')]
      .find((button) => button.textContent?.trim() === 'Try again')!
      .click();
    harness.detectChanges();
  }
  function flushDetail(characters: unknown[] = []) {
    http.expectOne('/api/experiences/42').flush({ ...response, characterCount: characters.length });
    http.expectOne('/api/experiences/42/chapters').flush([]);
    http.expectOne('/api/experiences/42/characters').flush(characters);
    harness.detectChanges();
  }

  it('derives dashboard totals, statuses and cards only from the real list response', async () => {
    await harness.navigateByUrl('/studio/experiences');
    expect(page(Dashboard).loading()).toBe(true);
    expect(harness.routeNativeElement!.querySelector('.stats')).toBeNull();
    http
      .expectOne({ method: 'GET', url: '/api/experiences' })
      .flush([
        response,
        { ...response, id: '43', title: 'A published story', status: 'PUBLISHED', chapterCount: 3 },
      ]);
    harness.detectChanges();
    expect(page(Dashboard).loading()).toBe(false);
    expect(
      [...harness.routeNativeElement!.querySelectorAll('.stat strong')].map((e) =>
        e.textContent?.trim(),
      ),
    ).toEqual(['2', '1', '1']);
    expect(harness.routeNativeElement!.querySelectorAll('app-experience-card')).toHaveLength(2);
    expect(
      page(Dashboard)
        .experiences()
        .map((e) => e.status),
    ).toEqual(['draft', 'published']);
    expect(harness.routeNativeElement!.textContent).not.toContain('The Last Signal');
  });

  it.each([
    [401, 'Your session has expired'],
    [403, 'You do not have permission'],
    [404, 'could not be found'],
    [409, 'conflicts with the current data'],
  ])(
    'shows HTTP %i without fixture fallback, then retries into the empty state',
    async (status, message) => {
      await harness.navigateByUrl('/studio/experiences');
      http
        .expectOne('/api/experiences')
        .flush({}, { status: status as number, statusText: 'Request rejected' });
      harness.detectChanges();
      expect(page(Dashboard).loading()).toBe(false);
      expect(harness.routeNativeElement!.querySelector('[role="alert"]')?.textContent).toContain(
        message,
      );
      expect(harness.routeNativeElement!.querySelectorAll('app-experience-card')).toHaveLength(0);
      expect(harness.routeNativeElement!.querySelector('.stats')).toBeNull();
      retry();
      expect(page(Dashboard).loading()).toBe(true);
      http.expectOne('/api/experiences').flush([]);
      harness.detectChanges();
      expect(harness.routeNativeElement!.textContent).toContain(
        'Every story starts with a question',
      );
      expect(page(Dashboard).experiences()).toEqual([]);
    },
  );

  it('preserves the metadata form after HTTP 400 and navigates after a successful POST', async () => {
    await harness.navigateByUrl('/studio/experiences/new');
    page(ExperienceForm).form.setValue(metadata);
    submit();
    const rejected = http.expectOne({ method: 'POST', url: '/api/experiences' });
    expect(rejected.request.body).toEqual(metadata);
    expect(harness.routeNativeElement!.querySelector('fieldset')?.disabled).toBe(true);
    rejected.flush(
      { message: 'Validation failed', fieldErrors: { summary: 'Please revise this summary.' } },
      { status: 400, statusText: 'Bad Request' },
    );
    harness.detectChanges();
    expect(page(ExperienceForm).form.getRawValue()).toEqual(metadata);
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')?.textContent).toContain(
      'Please revise this summary.',
    );
    expect(harness.routeNativeElement!.querySelector('fieldset')?.disabled).toBe(false);
    expect(TestBed.inject(Router).url).toBe('/studio/experiences/new');
    submit();
    const saved = http.expectOne({ method: 'POST', url: '/api/experiences' });
    expect(saved.request.body).toEqual(metadata);
    expect(saved.request.body.ownerId).toBeUndefined();
    expect(saved.request.body.status).toBeUndefined();
    saved.flush(response, { status: 201, statusText: 'Created' });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/studio/experiences/42'));
  });

  it('does not offer another create or a reset-to-new retry after acknowledged creation with a bad response', async () => {
    await harness.navigateByUrl('/studio/experiences/new');
    page(ExperienceForm).form.setValue(metadata);
    submit();
    http
      .expectOne({ method: 'POST', url: '/api/experiences' })
      .flush({ id: '42', title: metadata.title }, { status: 201, statusText: 'Created' });
    harness.detectChanges();
    expect(harness.routeNativeElement!.textContent).toContain('The server created the experience');
    expect(harness.routeNativeElement!.querySelector('form')).toBeNull();
    expect(harness.routeNativeElement!.textContent).not.toContain('Try again');
    expect(
      harness.routeNativeElement!.querySelector('a[href="/studio/experiences"]'),
    ).not.toBeNull();
    http.expectNone((request) => request.method === 'POST');
  });

  it('requires a read retry, not a repeated POST, when a saved character cannot be refreshed', async () => {
    await harness.navigateByUrl('/studio/experiences/42/characters');
    flushDetail();
    page(CharacterManager).open(null);
    harness.detectChanges();
    page(CharacterForm).form.setValue({
      name: 'Noor',
      role: 'protagonist',
      description: 'A friend carrying a difficult promise.',
    });
    submit();
    const character = {
      id: '8',
      name: 'Noor',
      role: 'PROTAGONIST',
      description: 'A friend carrying a difficult promise.',
    };
    const post = http.expectOne({ method: 'POST', url: '/api/experiences/42/characters' });
    expect(post.request.body).toEqual({
      name: character.name,
      role: character.role,
      description: character.description,
    });
    post.flush(character, { status: 201, statusText: 'Created' });
    http.expectOne('/api/experiences/42/chapters').flush([]);
    http.expectOne('/api/experiences/42/characters').flush([character]);
    http.expectOne('/api/experiences/42').flush({}, { status: 503, statusText: 'Unavailable' });
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('[role="alert"]')?.textContent).toContain(
      'Your change was saved',
    );
    expect(harness.routeNativeElement!.querySelector('form')).toBeNull();
    expect(page(CharacterManager).state.experience()).toBeNull();
    retry();
    flushDetail([character]);
    expect(page(CharacterManager).state.experience()?.characterCount).toBe(1);
    expect(harness.routeNativeElement!.textContent).toContain('Noor');
    http.expectNone((request) => request.method === 'POST');
  });
});
