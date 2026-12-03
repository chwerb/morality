import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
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
  readonly experience = computed(() =>
    this.experienceService.getById(this.params().get('experienceId') ?? ''),
  );
  readonly relatedExperiences = computed(() => {
    const current = this.experience();
    if (!current) return [];
    return this.experienceService
      .experiences()
      .filter((item) => item.id !== current.id)
      .sort(
        (a, b) =>
          this.sharedThemes(b.themes, current.themes) - this.sharedThemes(a.themes, current.themes),
      )
      .slice(0, 3);
  });

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }

  private sharedThemes(themes: readonly string[], current: readonly string[]): number {
    return themes.filter((theme) => current.includes(theme)).length;
  }
}
