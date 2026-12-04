import { computed, Injectable, signal } from '@angular/core';
import { Experience, ExperienceFilters, EXPERIENCE_THEMES } from './experience';
import { MOCK_EXPERIENCES } from './experience.mock';

@Injectable({ providedIn: 'root' })
export class ExperienceService {
  private readonly catalogue = signal<readonly Experience[]>(MOCK_EXPERIENCES);
  readonly experiences = this.catalogue.asReadonly();
  readonly themes = EXPERIENCE_THEMES;
  readonly featuredExperiences = computed(() => this.experiences().filter((item) => item.featured));

  getById(id: string): Experience | undefined {
    return this.experiences().find((item) => item.id === id);
  }

  filter({
    query = '',
    theme = '',
    maxDuration = 0,
    sort = 'featured',
  }: ExperienceFilters): Experience[] {
    const search = query.trim().toLocaleLowerCase();
    const results = this.experiences().filter((item) => {
      const text = [item.title, item.subtitle, item.description, ...item.themes]
        .join(' ')
        .toLocaleLowerCase();
      return (
        (!search || text.includes(search)) &&
        (!theme || item.themes.includes(theme)) &&
        (!maxDuration || item.durationMinutes <= maxDuration)
      );
    });

    if (sort === 'shortest') return results.sort((a, b) => a.durationMinutes - b.durationMinutes);
    if (sort === 'title') return results.sort((a, b) => a.title.localeCompare(b.title));
    return results.sort((a, b) => Number(b.featured) - Number(a.featured));
  }
}
