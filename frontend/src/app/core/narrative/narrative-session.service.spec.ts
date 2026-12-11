import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_BASE_URL } from '../auth/auth.config';
import { NarrativeSession, NarrativeSessionService } from './narrative-session.service';

describe('NarrativeSessionService', () => {
  const base = '/api/narrative/sessions/attempt';
  const current = {
    sessionId: 'attempt',
    visitNumber: 3,
    scene: { id: 'current-scene' },
  } as NarrativeSession;
  let api: NarrativeSessionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/' },
      ],
    });
    api = TestBed.inject(NarrativeSessionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('gets the current visit for the requested attempt', () => {
    api.current('attempt').subscribe((session) => expect(session).toEqual(current));
    http.expectOne({ method: 'GET', url: base }).flush(current);
  });

  it('submits the current visit and chosen option, not a destination', () => {
    api.advance(current, 'option').subscribe();
    const request = http.expectOne({ method: 'POST', url: `${base}/advance` });
    expect(request.request.serializeBody()).toBe(
      JSON.stringify({ visitNumber: 3, sceneId: 'current-scene', choiceId: 'option' }),
    );
    request.flush(current);
  });

  it('omits the option when continuing', () => {
    api.advance(current).subscribe();
    const request = http.expectOne({ method: 'POST', url: `${base}/advance` });
    expect(request.request.serializeBody()).toBe(
      JSON.stringify({ visitNumber: 3, sceneId: 'current-scene' }),
    );
    request.flush(current);
  });

  it('restarts against the original attempt and loads media from its scoped endpoint', () => {
    api.restart('attempt').subscribe((session) => expect(session.sessionId).toBe('new-attempt'));
    http.expectOne({ method: 'POST', url: `${base}/restart` }).flush({
      ...current,
      sessionId: 'new-attempt',
    });

    const image = new Blob([], { type: 'image/png' });
    api.image('attempt', 'asset').subscribe((blob) => expect(blob).toBe(image));
    const request = http.expectOne({ method: 'GET', url: `${base}/media/asset/content` });
    expect(request.request.responseType).toBe('blob');
    request.flush(image);
  });
});
