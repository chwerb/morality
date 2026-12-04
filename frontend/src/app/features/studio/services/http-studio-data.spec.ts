import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_BASE_URL } from '../../../core/auth/auth.config';
import { ExperienceInput } from '../models/studio.models';
import { HttpStudioDataService } from './http-studio-data';
import { STUDIO_DATA } from './studio-data';

describe('HttpStudioDataService', () => {
  let service: HttpStudioDataService;
  let http: HttpTestingController;
  const base = '/api/experiences';
  const input: ExperienceInput = {
    title: 'The promise',
    summary: 'A promise is tested by a difficult choice.',
    description: '',
    theme: 'Duty and care',
    estimatedMinutes: 20,
  };
  const dto = {
    ...input,
    id: 'e1',
    status: 'DRAFT',
    updatedAt: '2026-12-04T12:00:00Z',
    chapterCount: 2,
    characterCount: 1,
    sceneCount: null,
  };
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(HttpStudioDataService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  function detail(chapters: unknown[] = [], characters: unknown[] = []) {
    http.expectOne(`${base}/e1`).flush(dto);
    http.expectOne(`${base}/e1/chapters`).flush(chapters);
    http.expectOne(`${base}/e1/characters`).flush(characters);
  }

  it('uses HTTP by default and reads writer totals without fixtures or invented scene counts', () => {
    expect(TestBed.inject(STUDIO_DATA)).toBe(service);
    const result = vi.fn();
    service.listExperiences().subscribe(result);
    const request = http.expectOne(base);
    expect(request.request.method).toBe('GET');
    expect(request.request.params.keys()).toEqual([]); // owner comes from JWT, never client filtering
    request.flush([
      dto,
      { ...dto, id: 'legacy', summary: null, theme: null, estimatedMinutes: null },
    ]);
    expect(result.mock.calls[0][0][0]).toMatchObject({
      status: 'draft',
      chapterCount: 2,
      sceneCount: null,
    });
    expect(result.mock.calls[0][0][1]).toMatchObject({
      summary: '',
      theme: '',
      estimatedMinutes: null,
    });
  });

  it('composes detail from scoped resource lists and maps enums/order', () => {
    const result = vi.fn();
    service.getExperience('e1').subscribe(result);
    detail(
      [
        { id: 'c2', title: 'Second', description: null, position: 5, sceneCount: null },
        { id: 'c1', title: 'First', description: '', position: 1, sceneCount: null },
      ],
      [{ id: 'p1', name: 'Mara', description: 'A scientist.', role: 'PROTAGONIST' }],
    );
    expect(result.mock.calls[0][0].chapters.map((c: { id: string }) => c.id)).toEqual(['c1', 'c2']);
    expect(result.mock.calls[0][0].characters[0].role).toBe('protagonist');
    expect(result.mock.calls[0][0].chapters[0].sceneCount).toBeNull();
  });

  it('creates persistent metadata with an allowlisted body, without owner/status/counts', () => {
    const result = vi.fn();
    service
      .createExperience({ ...input, ownerId: 'other', status: 'PUBLISHED' } as ExperienceInput)
      .subscribe(result);
    const request = http.expectOne(base);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(input);
    request.flush(
      { ...dto, chapterCount: 0, characterCount: 0 },
      { status: 201, statusText: 'Created' },
    );
    expect(result.mock.calls[0][0]).toMatchObject({
      chapters: [],
      characters: [],
      status: 'draft',
    });
  });

  it('updates metadata then reloads and deletes an experience with a 204 response', () => {
    const result = vi.fn();
    service.updateExperience('e1', input).subscribe(result);
    const update = http.expectOne(`${base}/e1`);
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual(input);
    update.flush(dto);
    detail();
    expect(result).toHaveBeenCalledOnce();
    service.deleteExperience('e1').subscribe(result);
    const remove = http.expectOne(`${base}/e1`);
    expect(remove.request.method).toBe('DELETE');
    remove.flush(null, { status: 204, statusText: 'No Content' });
    expect(result).toHaveBeenLastCalledWith(null);
  });

  it('creates a chapter at max+1 across gaps and preserves server position on edit', () => {
    service.createChapter('e1', { title: 'Third', description: '' }).subscribe();
    http.expectOne(`${base}/e1/chapters`).flush([{ position: 1 }, { position: 7 }]);
    const create = http.expectOne(`${base}/e1/chapters`);
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual({ title: 'Third', description: '', position: 8 });
    create.flush({});
    detail();
    service.updateChapter('e1', 'c1', { title: 'Edited', description: '' }).subscribe();
    http.expectOne(`${base}/e1/chapters/c1`).flush({ position: 7 });
    const update = http.expectOne(`${base}/e1/chapters/c1`);
    expect(update.request.body.position).toBe(7);
    expect(update.request.method).toBe('PUT');
    update.flush({});
    detail();
  });

  it('reorders in one atomic request and reloads only after success', () => {
    service.reorderChapters('e1', ['c2', 'c1']).subscribe();
    const reorder = http.expectOne(`${base}/e1/chapters/reorder`);
    expect(reorder.request.method).toBe('PUT');
    expect(reorder.request.body).toEqual({ chapterIds: ['c2', 'c1'] });
    http.expectNone(`${base}/e1/chapters/c1`);
    reorder.flush([]);
    detail();
  });

  it('deletes chapters and characters via scoped DELETE and reloads 204 responses', () => {
    service.deleteChapter('e1', 'c1').subscribe();
    const chapter = http.expectOne(`${base}/e1/chapters/c1`);
    expect(chapter.request.method).toBe('DELETE');
    chapter.flush(null, { status: 204, statusText: 'No Content' });
    detail();
    service.deleteCharacter('e1', 'p1').subscribe();
    const character = http.expectOne(`${base}/e1/characters/p1`);
    expect(character.request.method).toBe('DELETE');
    character.flush(null, { status: 204, statusText: 'No Content' });
    detail();
  });

  it('persists narrative roles as API enums in character create and update bodies', () => {
    const values = {
      name: 'Mara',
      role: 'protagonist' as const,
      description: 'A scientist with a promise.',
    };
    service.createCharacter('e1', values).subscribe();
    const create = http.expectOne(`${base}/e1/characters`);
    expect(create.request.body).toEqual({ ...values, role: 'PROTAGONIST' });
    create.flush({});
    detail();
    service.updateCharacter('e1', 'p1', { ...values, role: 'antagonist' }).subscribe();
    const update = http.expectOne(`${base}/e1/characters/p1`);
    expect(update.request.method).toBe('PUT');
    expect(update.request.body.role).toBe('ANTAGONIST');
    update.flush({});
    detail();
  });

  it.each([0, 400, 401, 403, 404, 409, 500])(
    'propagates %s without any mock fallback',
    (status) => {
      const next = vi.fn();
      const error = vi.fn();
      service.listExperiences().subscribe({ next, error });
      const request = http.expectOne(base);
      if (status === 0) request.error(new ProgressEvent('error'));
      else
        request.flush(
          { detail: 'A safe domain error.', fieldErrors: { title: 'must not be blank' } },
          { status, statusText: 'Error' },
        );
      expect(next).not.toHaveBeenCalled();
      expect(error.mock.calls[0][0].status).toBe(status);
      expect(error.mock.calls[0][0].message).toBeTruthy();
      if (status === 500)
        expect(error.mock.calls[0][0].message).not.toContain('A safe domain error');
      if (status === 400)
        expect(error.mock.calls[0][0].message).toContain('title: must not be blank');
    },
  );

  it('distinguishes a successful write from a failed refresh to prevent duplicate submission', () => {
    const error = vi.fn();
    service
      .createCharacter('e1', { name: 'Mara', role: 'supporting', description: 'A scientist.' })
      .subscribe({ error });
    http.expectOne(`${base}/e1/characters`).flush({});
    http.expectOne(`${base}/e1/chapters`).flush([]);
    http.expectOne(`${base}/e1/characters`).flush([]);
    http.expectOne(`${base}/e1`).flush({}, { status: 503, statusText: 'Unavailable' });
    expect(error.mock.calls[0][0]).toMatchObject({ saved: true, status: 503 });
  });

  it('rejects incompatible baseline responses rather than showing fictitious statistics', () => {
    const error = vi.fn();
    service.listExperiences().subscribe({ error });
    http.expectOne(base).flush([{ id: 'e1', title: 'Old API' }]);
    expect(error.mock.calls[0][0].message).toContain('Studio API contract');
  });

  it('acknowledges creation when a successful POST returns an incompatible response', () => {
    const error = vi.fn();
    service.createExperience(input).subscribe({ error });
    http
      .expectOne(base)
      .flush({ id: 'e1', title: input.title }, { status: 201, statusText: 'Created' });
    expect(error.mock.calls[0][0]).toMatchObject({ saved: true });
    expect(error.mock.calls[0][0].message).toContain('do not create it again');
  });

  it('respects the coordinated configurable API boundary', () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/gateway/api/' },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(HttpStudioDataService).listExperiences().subscribe();
    http.expectOne('/gateway/api/experiences').flush([]);
  });
});
