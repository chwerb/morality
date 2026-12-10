import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MOCK_EXPERIENCES } from '../experiences/experience.mock';
import { Home } from './home';

describe('Home', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('shows the latest published experiences and the library link', async () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;
    expect(element.textContent).toContain('Loading featured experiences');
    TestBed.inject(HttpTestingController)
      .expectOne('/api/public/experiences')
      .flush([
        ...MOCK_EXPERIENCES,
        ...[3, 4].map((id) => ({ ...MOCK_EXPERIENCES[1], id: String(id) })),
      ]);
    await fixture.whenStable();
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(3);
    expect(element.querySelector('app-experience-card h3')?.textContent).toBe('The Last Light');
    expect(element.querySelector('.hero a')?.getAttribute('href')).toBe('/experiences');
  });

  it('shows an error rather than substituting fixture cards, and can retry', async () => {
    const fixture = TestBed.createComponent(Home);
    const http = TestBed.inject(HttpTestingController);
    const element: HTMLElement = fixture.nativeElement;
    fixture.detectChanges();
    http
      .expectOne('/api/public/experiences')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')).toBeTruthy();
    expect(element.querySelector('app-experience-card')).toBeNull();
    element.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    http.expectOne('/api/public/experiences').flush([]);
    await fixture.whenStable();
    expect(element.textContent).toContain('No experiences have been published');
  });
});
