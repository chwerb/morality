import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { PublicLayout } from '../../../layouts/public-layout/public-layout';
import { EXPERIENCE_ROUTES } from '../experiences.routes';

describe('ExperienceDetails routing within PublicLayout', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          {
            path: '',
            component: PublicLayout,
            children: [{ path: 'experiences', children: EXPERIENCE_ROUTES }],
          },
        ]),
      ],
    });
  });

  it('loads a story from the route parameter inside the existing shell', async () => {
    const harness = await RouterTestingHarness.create('/experiences/the-roots-of-evil');
    const element = harness.routeNativeElement!;
    expect(element.querySelector('h1')?.textContent).toBe('The Roots of Evil');
    expect(element.querySelectorAll('header.navbar')).toHaveLength(1);
    expect(element.querySelectorAll('footer.footer')).toHaveLength(1);
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(3);
    expect(element.querySelector('.hero-actions button')?.hasAttribute('disabled')).toBe(true);
  });

  it('updates story content when navigating between identifiers on the same route', async () => {
    const harness = await RouterTestingHarness.create('/experiences/the-roots-of-evil');
    await harness.navigateByUrl('/experiences/the-last-light');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toBe('The Last Light');
    expect(harness.routeNativeElement?.querySelector('.story-meta')?.textContent).toContain(
      '20 minutes',
    );
    const titles = Array.from(
      harness.routeNativeElement!.querySelectorAll('app-experience-card h3'),
    ).map((item) => item.textContent);
    expect(titles).not.toContain('The Last Light');
    expect(titles[0]).toBe('The Roots of Evil');
  });

  it('shows a recovery link for an unknown identifier', async () => {
    const harness = await RouterTestingHarness.create('/experiences/missing-story');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toBe(
      'This story is not in the anthology.',
    );
    expect(harness.routeNativeElement?.querySelector('.not-found a')?.getAttribute('href')).toBe(
      '/experiences',
    );
    expect(harness.routeNativeElement?.querySelector('.detail-hero')).toBeNull();
  });
});
