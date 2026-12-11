import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { MOCK_EXPERIENCES } from '../experience.mock';
import { ExperienceDetails } from './experience-details';

describe('ExperienceDetails', () => {
  const [first, second] = MOCK_EXPERIENCES;
  const params = new BehaviorSubject(convertToParamMap({ experienceId: first.id }));

  beforeEach(() => {
    params.next(convertToParamMap({ experienceId: first.id }));
    TestBed.configureTestingModule({
      imports: [ExperienceDetails],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { paramMap: params, snapshot: { paramMap: params.value } },
        },
      ],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('renders only published information, offers Begin and handles a removed story', async () => {
    const fixture = TestBed.createComponent(ExperienceDetails);
    const element: HTMLElement = fixture.nativeElement;
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    expect(element.textContent).toContain('Loading experience');
    http.expectOne('/api/public/experiences/' + first.id).flush({
      ...first,
      draftDescription: 'Private draft text',
    });
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/public/experiences').flush(MOCK_EXPERIENCES);
    });
    await fixture.whenStable();
    expect(element.querySelector('h1')?.textContent).toBe(first.title);
    expect(element.textContent).toContain(first.summary);
    expect(element.textContent).not.toContain('Private draft text');
    expect(element.querySelector('button')?.disabled).toBe(false);
    expect(element.querySelector('app-experience-card h3')?.textContent).toBe(second.title);

    params.next(convertToParamMap({ experienceId: second.id }));
    fixture.detectChanges();
    expect(element.textContent).not.toContain(first.title);
    http.expectOne('/api/public/experiences/' + second.id).flush(null, {
      status: 404,
      statusText: 'Not Found',
    });
    await fixture.whenStable();
    expect(element.querySelector('h1')?.textContent).toBe('This story is not in the anthology.');
    expect(element.querySelector('.not-found a')?.getAttribute('href')).toBe('/experiences');
  });

  it('returns signed-out visitors to this detail without starting a session', () => {
    const fixture = TestBed.createComponent(ExperienceDetails);
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture.componentInstance.begin(first.id);
    expect(navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { returnUrl: '/experiences/' + first.id },
    });
    TestBed.inject(HttpTestingController).expectNone('/api/narrative/sessions');
  });

  it('starts one attempt and opens the returned session', async () => {
    vi.spyOn(TestBed.inject(AuthService), 'ensureSession').mockReturnValue(of(true));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(ExperienceDetails);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('/api/public/experiences/' + first.id).flush(first);
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/public/experiences').flush(MOCK_EXPERIENCES);
    });
    fixture.componentInstance.begin(first.id);
    fixture.componentInstance.begin(first.id);
    const request = http.expectOne({ method: 'POST', url: '/api/narrative/sessions' });
    expect(request.request.body).toEqual({ experienceId: first.id });
    request.flush({ sessionId: 'returned-session' });
    expect(navigate).toHaveBeenCalledWith(['/play', 'returned-session']);
  });

  it('distinguishes a failed request from a missing story', async () => {
    const fixture = TestBed.createComponent(ExperienceDetails);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/public/experiences/' + first.id)
      .flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('h1').textContent).toBe(
      'Could not load this experience.',
    );
  });
});
