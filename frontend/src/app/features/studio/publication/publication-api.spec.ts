import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../core/auth/auth.config';
import { PublicationApi } from './publication-api';

describe('PublicationApi', () => {
  let api: PublicationApi;
  let http: HttpTestingController;
  const url = '/api/experiences/a%2Fb/publication';
  const release = { versionId: 'version', versionNumber: 1, publishedAt: '2026-12-10T12:00:00Z' };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/' },
      ],
    });
    api = TestBed.inject(PublicationApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reads current status and the latest public version', async () => {
    const result = firstValueFrom(api.status('a/b'));
    const status = { experienceId: 'a/b', status: 'PUBLISHED', latestVersion: release };
    http.expectOne({ url, method: 'GET' }).flush(status);
    expect(await result).toEqual(status);
  });

  it('publishes the saved draft without submitting a local validation result', async () => {
    const result = firstValueFrom(api.publish('a/b'));
    const request = http.expectOne({ url, method: 'POST' });
    expect(request.request.body).toBeNull();
    request.flush(release, { status: 201, statusText: 'Created' });
    expect(await result).toEqual(release);
  });
});
