import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subject, switchMap, catchError, EMPTY, startWith, tap } from 'rxjs';
import { ExperienceCard } from '../components/experience-card';
import { StudioState } from '../components/studio-state';
import { ExperienceStatus, ExperienceSummary } from '../models/studio.models';
import { STUDIO_DATA, studioErrorMessage } from '../services/mock-studio-data';

@Component({
  imports: [ReactiveFormsModule, RouterLink, ExperienceCard, StudioState],
  selector: 'app-dashboard',
  styleUrls: ['../studio-page.css', './dashboard.css'],
  templateUrl: './dashboard.html',
})
export class Dashboard {
  private readonly data = inject(STUDIO_DATA);
  private readonly refresh = new Subject<void>();
  readonly experiences = signal<ExperienceSummary[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly status = signal<'all' | ExperienceStatus>('all');
  readonly search = new FormControl('', { nonNullable: true });
  readonly query = signal('');
  readonly drafts = computed(() => this.experiences().filter((e) => e.status === 'draft').length);
  readonly published = computed(
    () => this.experiences().filter((e) => e.status === 'published').length,
  );
  readonly filtered = computed(() =>
    this.experiences().filter(
      (e) =>
        (this.status() === 'all' || e.status === this.status()) &&
        `${e.title} ${e.theme} ${e.summary}`
          .toLowerCase()
          .includes(this.query().trim().toLowerCase()),
    ),
  );

  constructor() {
    const destroyRef = inject(DestroyRef);
    this.search.valueChanges
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe((value) => this.query.set(value));
    this.refresh
      .pipe(
        startWith(undefined),
        tap(() => {
          this.loading.set(true);
          this.error.set('');
        }),
        switchMap(() =>
          this.data.listExperiences().pipe(
            catchError((error) => {
              this.error.set(studioErrorMessage(error));
              this.loading.set(false);
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe((experiences) => {
        this.experiences.set(experiences);
        this.loading.set(false);
      });
  }
  reload() {
    this.refresh.next();
  }
  clearFilters() {
    this.search.setValue('');
    this.status.set('all');
  }
}
