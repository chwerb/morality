import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  catchError,
  combineLatest,
  distinctUntilChanged,
  EMPTY,
  finalize,
  forkJoin,
  map,
  of,
  shareReplay,
  skip,
  startWith,
  Subject,
  switchMap,
  takeUntil,
  tap,
} from 'rxjs';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { WorkspaceNav } from '../components/workspace-nav';
import type {
  GraphValidation,
  StoryGraphResponse,
  ValidationIssue,
} from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';
import { STUDIO_DATA, studioErrorMessage } from '../services/studio-data';
import { StoryGraphApi } from '../story-graph/story-graph-api';
import { PublicationApi, PublicationStatus } from './publication-api';
import { PublicationPreview } from './publication-preview';
import { readiness } from './publication-readiness';

interface Review {
  experience: StudioExperience;
  publication: PublicationStatus | null;
  validation: GraphValidation;
  graph: StoryGraphResponse;
}

@Component({
  selector: 'app-publication-page',
  imports: [DatePipe, RouterLink, StudioConfirmDialog, WorkspaceNav, PublicationPreview],
  templateUrl: './publication-page.html',
  styleUrls: ['../studio-page.css', './publication-page.css'],
})
export class PublicationPage {
  private readonly api = inject(PublicationApi);
  private readonly story = inject(StoryGraphApi);
  private readonly studio = inject(STUDIO_DATA);
  private readonly destroy = inject(DestroyRef);
  private readonly ids = inject(ActivatedRoute).paramMap.pipe(
    map((params) => params.get('experienceId') ?? ''),
    distinctUntilChanged(),
    shareReplay({ bufferSize: 1, refCount: true }),
  );
  private readonly reloads = new Subject<void>();

  protected readonly review = signal<Review | null>(null);
  protected readonly loading = signal(true);
  protected readonly submitting = signal(false);
  protected readonly confirming = signal(false);
  protected readonly previewing = signal(false);
  protected readonly loadError = signal('');
  protected readonly statusError = signal('');
  protected readonly actionError = signal('');
  protected readonly success = signal('');
  protected readonly mustRefresh = signal(false);
  protected readonly checklist = computed(() => {
    const review = this.review();
    return review && readiness(review.experience, review.graph, review.validation);
  });
  protected readonly canPublish = computed(() => {
    const review = this.review();
    return (
      !!review?.publication &&
      review.validation.ready &&
      !this.loading() &&
      !this.submitting() &&
      !this.mustRefresh()
    );
  });

  constructor() {
    combineLatest([this.ids, this.reloads.pipe(startWith(undefined))])
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.review.set(null);
          this.loadError.set('');
          this.statusError.set('');
          this.actionError.set('');
          this.success.set('');
          this.mustRefresh.set(false);
          this.confirming.set(false);
          this.previewing.set(false);
        }),
        switchMap(([id]) =>
          forkJoin({
            experience: this.studio.getExperience(id),
            validation: this.story.validate(id),
            publication: this.api.status(id).pipe(
              catchError((error: unknown) => {
                this.statusError.set(
                  error instanceof HttpErrorResponse && error.status === 404
                    ? 'Publication status is unavailable. This server may not support publishing yet.'
                    : studioErrorMessage(error),
                );
                return of(null);
              }),
            ),
            graph: this.story.graph(id),
          }).pipe(
            catchError((error: unknown) => {
              this.loadError.set(studioErrorMessage(error));
              this.loading.set(false);
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(this.destroy),
      )
      .subscribe((review) => {
        this.review.set(review);
        this.loading.set(false);
      });
  }

  protected reload() {
    if (!this.submitting()) this.reloads.next();
  }

  protected issueIsContent({ code }: ValidationIssue) {
    return /BLOCK|CONTENT|MEDIA|CHARACTER/.test(code);
  }

  protected publish() {
    const review = this.review();
    if (!review || !this.confirming() || !this.canPublish()) return;
    this.submitting.set(true);
    this.actionError.set('');
    this.success.set('');
    this.api
      .publish(review.experience.id)
      .pipe(
        takeUntil(this.ids.pipe(skip(1))),
        takeUntilDestroyed(this.destroy),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (version) => {
          this.confirming.set(false);
          this.mustRefresh.set(true);
          this.review.set({
            ...review,
            experience: { ...review.experience, status: 'published' },
            publication: {
              experienceId: review.experience.id,
              status: 'PUBLISHED',
              latestVersion: version,
            },
          });
          this.success.set(`Version ${version.versionNumber} is now public.`);
        },
        error: (error: unknown) => {
          this.confirming.set(false);
          if (
            error instanceof HttpErrorResponse &&
            error.status === 422 &&
            error.error?.ready === false &&
            Array.isArray(error.error.issues)
          ) {
            this.review.set({ ...review, validation: error.error });
            this.actionError.set(
              'Nothing was published. Review the server’s validation issues below.',
            );
          } else {
            this.actionError.set(
              error instanceof HttpErrorResponse && error.status === 409
                ? `Publication conflict. ${studioErrorMessage(error)}`
                : `Publication could not be confirmed. ${studioErrorMessage(error)} Refresh the status before retrying.`,
            );
          }
          this.mustRefresh.set(true);
        },
      });
  }
}
