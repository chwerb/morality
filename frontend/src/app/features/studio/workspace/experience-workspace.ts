import { DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { StudioState } from '../components/studio-state';
import { WorkspaceNav } from '../components/workspace-nav';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-experience-workspace',
  imports: [DatePipe, RouterLink, StudioState, WorkspaceNav, StudioConfirmDialog],
  providers: [StudioWorkspaceState],
  templateUrl: './experience-workspace.html',
  styleUrl: '../studio-page.css',
})
export class ExperienceWorkspace {
  readonly state = inject(StudioWorkspaceState);
  readonly removing = signal(false);
  private readonly router = inject(Router);

  constructor() {
    effect(() => {
      if (this.state.loading()) this.removing.set(false);
    });
  }

  confirmRemoval() {
    this.state.actionError.set('');
    this.removing.set(true);
  }

  remove() {
    const experience = this.state.experience();
    if (!experience || !this.removing()) return;
    this.state.mutate(
      this.state.data.deleteExperience(experience.id).pipe(map(() => experience)),
      'Experience removed.',
      () => {
        this.removing.set(false);
        void this.router.navigate(['/studio/experiences']);
      },
    );
  }
}
