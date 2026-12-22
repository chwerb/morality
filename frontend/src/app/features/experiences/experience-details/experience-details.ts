import { httpErrorMessage } from '../../../core/http-error';
import { DurationPipe } from '../duration.pipe';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  signal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, of, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { NarrativeSessionService } from '../../../core/narrative/narrative-session.service';
import { ExperienceCard } from '../components/experience-card/experience-card';
import { experienceCover } from '../experience-cover';
import { ExperienceService } from '../experience.service';

@Component({
  selector: 'app-experience-details',
  imports: [RouterLink, ExperienceCard, DurationPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './experience-details.html',
  styleUrl: './experience-details.css',
})
export class ExperienceDetails {
  protected readonly experienceCover = experienceCover;
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly sessions = inject(NarrativeSessionService);
  private readonly destroyRef = inject(DestroyRef);
  readonly beginning = signal(false);
  readonly beginError = signal('');
  private readonly experienceService = inject(ExperienceService);
  private readonly params = toSignal(this.route.paramMap, {
    initialValue: this.route.snapshot.paramMap,
  });
  readonly detail = rxResource({
    params: () => this.params().get('experienceId') ?? undefined,
    stream: ({ params }) => this.experienceService.getById(params),
  });
  private readonly catalogue = rxResource({
    params: () => (this.detail.hasValue() ? this.detail.value()?.id : undefined),
    stream: () => this.experienceService.list(),
  });
  readonly experience = computed(() => (this.detail.hasValue() ? this.detail.value() : undefined));
  readonly relatedExperiences = computed(() => {
    const current = this.experience();
    if (!current || !this.catalogue.hasValue()) return [];
    return this.catalogue
      .value()
      .filter((item) => item.id !== current.id)
      .sort(
        (a, b) =>
          Number(!!current.theme && b.theme === current.theme) -
          Number(!!current.theme && a.theme === current.theme),
      )
      .slice(0, 3);
  });

  begin(experienceId: string): void {
    if (this.beginning()) return;
    this.beginning.set(true);
    this.beginError.set('');
    this.auth
      .ensureSession()
      .pipe(
        switchMap((authenticated) => {
          if (!authenticated) {
            void this.signInToBegin(experienceId);
            return of(null);
          }
          return this.sessions.start(experienceId);
        }),
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.beginning.set(false)),
      )
      .subscribe({
        next: (session) => {
          if (session && this.experience()?.id === experienceId) {
            void this.router.navigate(['/play', session.sessionId]);
          }
        },
        error: (error) => {
          if (this.experience()?.id !== experienceId) return;
          if (!this.auth.authenticated()) void this.signInToBegin(experienceId);
          else this.beginError.set(httpErrorMessage(error, 'Could not begin this experience. Try again.'));
        },
      });
  }

  private signInToBegin(experienceId: string): Promise<boolean> {
    return this.router.navigate(['/login'], {
      queryParams: {
        returnUrl: this.router.serializeUrl(
          this.router.createUrlTree(['/experiences', experienceId]),
        ),
      },
    });
  }

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }
}
