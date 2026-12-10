import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { ExperienceCard } from '../experiences/components/experience-card/experience-card';
import { ExperienceService } from '../experiences/experience.service';

@Component({
  imports: [RouterLink, ExperienceCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-home',
  styleUrl: './home.css',
  templateUrl: './home.html',
})
export class Home {
  private readonly router = inject(Router);
  private readonly experienceService = inject(ExperienceService);
  readonly catalogue = rxResource({ stream: () => this.experienceService.list() });
  readonly featuredExperiences = computed(() =>
    this.catalogue.hasValue() ? this.catalogue.value().slice(0, 3) : [],
  );

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }
}
