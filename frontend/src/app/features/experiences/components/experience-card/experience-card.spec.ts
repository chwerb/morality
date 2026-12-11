import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MOCK_EXPERIENCES } from '../../experience.mock';
import { ExperienceCard } from './experience-card';

describe('ExperienceCard', () => {
  let fixture: ComponentFixture<ExperienceCard>;
  const story = MOCK_EXPERIENCES[0];

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ExperienceCard] }).compileComponents();
    fixture = TestBed.createComponent(ExperienceCard);
    fixture.componentRef.setInput('experience', story);
    await fixture.whenStable();
  });

  it('renders the supplied story metadata without inventing a cover', () => {
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('img')).toBeNull();
    expect(element.querySelector('h3')?.textContent).toBe(story.title);
    expect(element.textContent).toContain(`${story.estimatedMinutes} min`);
    expect(element.querySelector('button')?.getAttribute('aria-label')).toBe(
      `Explore ${story.title}`,
    );
  });

  it('emits the selected story identifier through @Output when Explore is activated', () => {
    const received: string[] = [];
    fixture.componentInstance.explore.subscribe((id) => received.push(id));
    (fixture.nativeElement as HTMLElement).querySelector('button')!.click();
    expect(received).toEqual([story.id]);
  });
});
