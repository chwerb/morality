import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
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
  readonly experienceService = inject(ExperienceService);

  explore(id: string): void {
    void this.router.navigate(['/experiences', id]);
  }
}
