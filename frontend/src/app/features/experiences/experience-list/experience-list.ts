import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { ExperienceCard } from '../components/experience-card/experience-card';
import { ExperienceSort, ExperienceTheme } from '../experience';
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
  readonly experienceService = inject(ExperienceService);
  readonly query = signal('');
  readonly theme = signal<ExperienceTheme | ''>('');
  readonly maxDuration = signal(0);
  readonly sort = signal<ExperienceSort>('featured');
  readonly experiences = computed(() =>
    this.experienceService.filter({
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
