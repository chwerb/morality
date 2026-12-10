import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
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

  it('renders only published information, disables playback and handles a removed story', async () => {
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
    expect(element.querySelector('button')?.disabled).toBe(true);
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
