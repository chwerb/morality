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

  it('renders the supplied story and accessible photograph', () => {
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('h3')?.textContent).toBe(story.title);
    expect(element.querySelector('img')?.getAttribute('src')).toBe(story.image);
    expect(element.querySelector('img')?.alt).toBe(story.imageAlt);
    expect(element.textContent).toContain(`${story.durationMinutes} min`);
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
