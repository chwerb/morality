import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Dashboard } from './dashboard';
import { MockStudioDataService, STUDIO_MOCK_DELAY } from '../services/testing/mock-studio-data';
import { STUDIO_DATA } from '../services/studio-data';

describe('Dashboard', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        provideRouter([]),
        { provide: STUDIO_MOCK_DELAY, useValue: 0 },
        { provide: STUDIO_DATA, useExisting: MockStudioDataService },
      ],
    });
  });
  it('loads experiences, combines search and status, and clears filters', async () => {
    const fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Loading your experiences');
    await vi.waitFor(() => expect(fixture.componentInstance.loading()).toBe(false));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('app-experience-card')).toHaveLength(3);
    expect(fixture.componentInstance.drafts()).toBe(2);
    expect(fixture.componentInstance.published()).toBe(1);
    fixture.componentInstance.search.setValue('  JUSTICE ');
    fixture.componentInstance.status.set('published');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('app-experience-card')).toHaveLength(1);
    fixture.componentInstance.status.set('draft');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No matching experiences');
    fixture.componentInstance.clearFilters();
    expect(fixture.componentInstance.filtered()).toHaveLength(3);
  });

  it('offers retry after a load error and then renders the empty state', async () => {
    const listExperiences = vi
      .fn()
      .mockReturnValueOnce(throwError(() => new Error('offline')))
      .mockReturnValue(of([]));
    TestBed.overrideProvider(STUDIO_DATA, { useValue: { listExperiences } });
    const fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeTruthy();
    (fixture.nativeElement.querySelector('app-studio-state button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Every story starts with a question');
    expect(listExperiences).toHaveBeenCalledTimes(2);
  });

  it('uses fixtures only through an explicit test provider', () => {
    expect(TestBed.inject(STUDIO_DATA)).toBe(TestBed.inject(MockStudioDataService));
  });

  it('derives totals from the supplied response and labels unavailable legacy metadata', () => {
    TestBed.overrideProvider(STUDIO_DATA, {
      useValue: {
        listExperiences: () =>
          of([
            {
              id: 'legacy',
              title: 'An existing story',
              summary: '',
              theme: '',
              description: '',
              estimatedMinutes: null,
              status: 'draft',
              updatedAt: '2026-12-04T12:00:00Z',
              chapterCount: 2,
              characterCount: 3,
              sceneCount: null,
            },
          ]),
      },
    });
    const fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
    expect(fixture.componentInstance.experiences()).toHaveLength(1);
    expect(fixture.componentInstance.drafts()).toBe(1);
    expect(fixture.componentInstance.published()).toBe(0);
    expect(fixture.nativeElement.textContent).toContain('Theme not set');
    expect(fixture.nativeElement.textContent).toContain('Duration not set');
    expect(fixture.nativeElement.textContent).toContain('2 chapters');
    expect(fixture.nativeElement.textContent).not.toContain('The Last Signal');
  });
});
