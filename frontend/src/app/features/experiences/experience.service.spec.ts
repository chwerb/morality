import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { MOCK_EXPERIENCES } from './experience.mock';
import { ExperienceService } from './experience.service';

describe('ExperienceService', () => {
  let service: ExperienceService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ExperienceService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reads the anonymous catalogue with no unsupported query parameters', async () => {
    const response = firstValueFrom(service.list());
    const request = http.expectOne('/api/public/experiences');
    expect(request.request.method).toBe('GET');
    request.flush(MOCK_EXPERIENCES);
    await expect(response).resolves.toEqual(MOCK_EXPERIENCES);
  });

  it.each([404, 410])('resolves a %i detail response as no longer available', async (status) => {
    const id = MOCK_EXPERIENCES[0].id;
    const response = firstValueFrom(service.getById(id));
    http.expectOne('/api/public/experiences/' + id).flush(null, { status, statusText: 'Gone' });
    await expect(response).resolves.toBeNull();
  });

  it('treats legacy fixture links as unavailable without calling the API', async () => {
    await expect(firstValueFrom(service.getById('the-roots-of-evil'))).resolves.toBeNull();
    http.expectNone(() => true);
  });

  it('combines summary search, theme and duration; does not treat missing duration as zero', () => {
    const [first, second] = MOCK_EXPERIENCES;
    const entries = [{ ...first, title: 'Untimed', estimatedMinutes: null }, second, first];
    const filters = {
      query: ' SIGNAL ',
      theme: 'Sacrifice',
      maxDuration: 20,
      sort: 'shortest',
    } as const;
    expect(service.filter(entries, filters)).toEqual([first]);
    expect(service.filter(entries, { ...filters, query: '', theme: '', maxDuration: 0 })).toEqual([
      first,
      second,
      entries[0],
    ]);
    expect(
      service.filter(entries, { query: '', theme: '', maxDuration: 0, sort: 'featured' }),
    ).toEqual(entries);
    expect(
      service.filter(entries, { query: '', theme: '', maxDuration: 0, sort: 'title' }),
    ).toEqual([first, second, entries[0]]);
  });
});
