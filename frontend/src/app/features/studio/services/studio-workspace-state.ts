import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import {
  catchError,
  combineLatest,
  EMPTY,
  finalize,
  map,
  Observable,
  skip,
  startWith,
  Subject,
  switchMap,
  takeUntil,
  tap,
} from 'rxjs';
import { StudioExperience } from '../models/studio.models';
import { STUDIO_DATA, StudioDataError, studioErrorMessage } from './studio-data';

/** A fresh instance per page; switchMap cancels requests when the route ID changes. */
@Injectable()
export class StudioWorkspaceState {
  readonly data = inject(STUDIO_DATA);
  readonly experience = signal<StudioExperience | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly actionError = signal('');
  readonly notice = signal('');
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly refresh = new Subject<void>();

  constructor() {
    combineLatest([
      this.route.paramMap.pipe(map((params) => params.get('experienceId') ?? '')),
      this.refresh.pipe(startWith(undefined)),
    ])
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.error.set('');
          this.actionError.set('');
          this.notice.set('');
          this.experience.set(null);
        }),
        switchMap(([id]) => {
          if (!id) {
            this.loading.set(false);
            return EMPTY;
          }
          return this.data.getExperience(id).pipe(
            catchError((error) => {
              this.error.set(studioErrorMessage(error));
              this.loading.set(false);
              return EMPTY;
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((experience) => {
        this.experience.set(experience);
        this.loading.set(false);
      });
  }

  reload() {
    this.refresh.next();
  }

  mutate(
    operation: Observable<StudioExperience>,
    message: string,
    onSuccess: (experience: StudioExperience) => void = () => {},
  ) {
    if (this.busy()) return;
    this.busy.set(true);
    this.actionError.set('');
    this.notice.set('');
    operation
      .pipe(
        takeUntil(this.route.paramMap.pipe(skip(1))),
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (experience) => {
          this.experience.set(experience);
          this.notice.set(message);
          onSuccess(experience);
        },
        error: (error) => {
          if (error instanceof StudioDataError && error.saved) {
            // The POST/PUT/DELETE succeeded. Require a fresh read instead of
            // offering a retry that might create the same chapter/character twice.
            this.error.set(error.message);
            this.experience.set(null);
          } else {
            this.actionError.set(studioErrorMessage(error));
          }
        },
      });
  }
}
