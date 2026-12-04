import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { StudioState } from '../components/studio-state';
import { WorkspaceNav } from '../components/workspace-nav';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-experience-workspace',
  imports: [DatePipe, RouterLink, StudioState, WorkspaceNav],
  providers: [StudioWorkspaceState],
  templateUrl: './experience-workspace.html',
  styleUrl: '../studio-page.css',
})
export class ExperienceWorkspace {
  readonly state = inject(StudioWorkspaceState);
}
