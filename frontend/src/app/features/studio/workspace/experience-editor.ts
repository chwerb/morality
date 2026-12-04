import { Component, inject } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ExperienceForm } from '../components/experience-form';
import { StudioState } from '../components/studio-state';
import { ExperienceInput } from '../models/studio.models';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-experience-editor',
  imports: [RouterLink, ExperienceForm, StudioState],
  providers: [StudioWorkspaceState],
  styleUrl: '../studio-page.css',
  template: `
    <a class="back" [routerLink]="backLink"
      >← {{ isNew ? 'All experiences' : 'Back to workspace' }}</a
    >
    <header class="page-header">
      <div>
        <p class="eyebrow">Morality Studio</p>
        <h1>{{ isNew ? 'A new experience' : 'Edit experience' }}</h1>
        <p class="text-muted">
          {{
            isNew
              ? 'Start with a question worth exploring.'
              : 'Refine the introduction to your narrative.'
          }}
        </p>
      </div>
    </header>
    @if (state.loading()) {
      <app-studio-state kind="loading" title="Loading experience details…" />
    } @else if (state.error()) {
      @if (isNew) {
        <section class="card" role="alert">
          <h2>Experience created; response unavailable</h2>
          <p>{{ state.error() }}</p>
          <a class="btn btn-outline" routerLink="/studio/experiences">Back to experiences</a>
        </section>
      } @else {
        <app-studio-state
          kind="error"
          title="Experience unavailable"
          [description]="state.error()"
          (retry)="state.reload()"
        />
      }
    } @else {
      @if (state.actionError()) {
        <p class="notice error" role="alert">
          {{ state.actionError() }} Your entries are still here; try saving again.
        </p>
      }
      <section class="card">
        <app-experience-form
          [value]="isNew ? null : state.experience()"
          [saving]="state.busy()"
          (saved)="save($event)"
          (cancelled)="cancel()"
        />
      </section>
    }
  `,
})
export class ExperienceEditor {
  readonly state = inject(StudioWorkspaceState);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly isNew = !this.route.snapshot.paramMap.has('experienceId');
  get backLink() {
    return this.isNew
      ? ['/studio/experiences']
      : ['/studio/experiences', this.route.snapshot.paramMap.get('experienceId')!];
  }
  cancel() {
    void this.router.navigate(this.backLink);
  }
  save(input: ExperienceInput) {
    const id = this.state.experience()?.id;
    if (!this.isNew && !id) return;
    const request = this.isNew
      ? this.state.data.createExperience(input)
      : this.state.data.updateExperience(id!, input);
    this.state.mutate(request, 'Experience saved.', (experience) => {
      void this.router.navigate(['/studio/experiences', experience.id]);
    });
  }
}
