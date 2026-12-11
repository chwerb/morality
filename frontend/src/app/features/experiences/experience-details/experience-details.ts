import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ExperienceCard } from '../components/experience-card/experience-card';
import { ExperienceService } from '../experience.service';

@Component({
  selector: 'app-experience-details',
  imports: [RouterLink, ExperienceCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './experience-details.html',
  styleUrl: './experience-details.css',
})
export class ExperienceDetails {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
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

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }
}
