import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MOCK_EXPERIENCES } from '../experience.mock';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ExperienceList } from './experience-list';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';

describe('ExperienceList', () => {
  let component: ExperienceList;
  let fixture: ComponentFixture<ExperienceList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ExperienceList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ExperienceList);
    component = fixture.componentInstance;
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/public/experiences')
      .flush(MOCK_EXPERIENCES);
    await fixture.whenStable();
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('combines the visible search, theme and duration controls', async () => {
    const element = fixture.nativeElement as HTMLElement;
    const search = element.querySelector<HTMLInputElement>('#experience-search')!;
    search.value = 'LIGHT';
    search.dispatchEvent(new Event('input'));
    const theme = Array.from(element.querySelectorAll<HTMLButtonElement>('.theme-filter')).find(
      (button) => button.textContent?.trim() === 'Sacrifice',
    )!;
    theme.click();
    const duration = element.querySelector<HTMLSelectElement>('#experience-duration')!;
    duration.value = '20';
    duration.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(1);
    expect(element.querySelector('app-experience-card h3')?.textContent).toBe('The Last Light');
    expect(theme.getAttribute('aria-pressed')).toBe('true');
    expect(element.querySelector('[role="status"]')?.textContent).toContain(
      '1 experience to explore',
    );
  });

  it('renders the empty state and resets controls from its action', async () => {
    const element = fixture.nativeElement as HTMLElement;
    const search = element.querySelector<HTMLInputElement>('#experience-search')!;
    search.value = 'unfindable-story';
    search.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(element.querySelector('.empty-state h3')?.textContent).toBe('No stories found.');
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(0);
    element.querySelector<HTMLButtonElement>('.empty-state button')!.click();
    await fixture.whenStable();
    expect(search.value).toBe('');
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(2);
    expect(component.hasFilters()).toBe(false);
  });

  it('sorts cards through the visible sort selector', async () => {
    const element = fixture.nativeElement as HTMLElement;
    const select = element.querySelector<HTMLSelectElement>('#experience-sort')!;
    select.value = 'shortest';
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    expect(element.querySelector('app-experience-card h3')?.textContent).toBe('The Last Light');
  });

  it('handles the child card event by requesting its details route', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('app-experience-card button')!
      .click();
    expect(navigate).toHaveBeenCalledWith(['/experiences', MOCK_EXPERIENCES[0].id]);
  });
});
