import { HttpEventType, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_BASE_URL } from '../auth/auth.config';
import { authInterceptor } from '../auth/auth.interceptor';
import { AuthService } from '../auth/auth.service';
import { MediaService } from './media.service';

describe('MediaService', () => {
  const collection = '/api/experiences/story/media';
  let requests: HttpTestingController;
  let service: MediaService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api' },
        {
          provide: AuthService,
          useValue: { apiUrl: '/api', isApiUrl: () => true, getAccessToken: () => 'test-token' },
        },
      ],
    });
    requests = TestBed.inject(HttpTestingController);
    service = TestBed.inject(MediaService);
  });

  afterEach(() => requests.verify());

  it('fetches protected content as a Blob, attaching the token only as a header', () => {
    const receive = vi.fn();
    const blob = new Blob(['image'], { type: 'image/png' });
    service.content('story', 'image').subscribe(receive);
    const request = requests.expectOne(`${collection}/image/content`);
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    expect(request.request.headers.get('Authorization')).toBe('Bearer test-token');
    request.flush(blob);
    expect(receive).toHaveBeenCalledWith(blob);
  });

  it('uploads the file in a multipart body and observes upload progress', () => {
    const file = new File(['image'], 'scene.png', { type: 'image/png' });
    const receive = vi.fn();
    service.upload('story', file).subscribe(receive);
    const request = requests.expectOne({ method: 'POST', url: collection });
    expect(request.request.body.get('file')).toBe(file);
    expect(request.request.headers.has('Content-Type')).toBe(false);
    expect(request.request.reportUploadProgress).toBe(true);
    const progress = { type: HttpEventType.UploadProgress, loaded: 2, total: 5 } as const;
    request.event(progress);
    expect(receive).toHaveBeenCalledWith(progress);
    request.flush({ id: 'image' }, { status: 201, statusText: 'Created' });
  });
});
