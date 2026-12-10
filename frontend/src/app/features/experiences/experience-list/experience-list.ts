import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { ExperienceCard } from '../components/experience-card/experience-card';
import { ExperienceSort } from '../experience';
import { ExperienceService } from '../experience.service';

@Component({
  imports: [ExperienceCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-experience-list',
  styleUrl: './experience-list.css',
  templateUrl: './experience-list.html',
})
export class ExperienceList {
  private readonly router = inject(Router);
  private readonly experienceService = inject(ExperienceService);
  readonly catalogue = rxResource({ stream: () => this.experienceService.list() });
  private readonly entries = computed(() =>
    this.catalogue.hasValue() ? this.catalogue.value() : [],
  );
  readonly themes = computed(() =>
    [...new Set(this.entries().flatMap(({ theme }) => (theme ? [theme] : [])))].sort((a, b) =>
      a.localeCompare(b),
    ),
  );
  readonly query = signal('');
  readonly theme = signal('');
  readonly maxDuration = signal(0);
  readonly sort = signal<ExperienceSort>('featured');
  readonly experiences = computed(() =>
    this.experienceService.filter(this.entries(), {
      query: this.query(),
      theme: this.theme(),
      maxDuration: this.maxDuration(),
      sort: this.sort(),
    }),
  );
  readonly hasFilters = computed(() => !!this.query() || !!this.theme() || !!this.maxDuration());

  updateQuery(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
  }

  updateDuration(event: Event): void {
    this.maxDuration.set(Number((event.target as HTMLSelectElement).value));
  }

  updateSort(event: Event): void {
    this.sort.set((event.target as HTMLSelectElement).value as ExperienceSort);
  }

  clearFilters(): void {
    this.query.set('');
    this.theme.set('');
    this.maxDuration.set(0);
  }

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }
}
