import { Component, Input } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { StudioExperience } from '../models/studio.models';

@Component({
  selector: 'app-workspace-nav',
  imports: [RouterLink, RouterLinkActive],
  template: ` <a class="back" routerLink="/studio/experiences">← All experiences</a>
    <header>
      <div>
        <p class="eyebrow">Experience workspace</p>
        <h1>{{ experience.title }}</h1>
      </div>
      <span class="status">{{ experience.status === 'published' ? 'Published' : 'Draft' }}</span>
    </header>
    <nav aria-label="Experience sections">
      <a
        [routerLink]="['/studio/experiences', experience.id]"
        routerLinkActive="active"
        [routerLinkActiveOptions]="{ exact: true }"
        ariaCurrentWhenActive="page"
        >Overview</a
      >
      <a
        [routerLink]="['/studio/experiences', experience.id, 'chapters']"
        routerLinkActive="active"
        ariaCurrentWhenActive="page"
        >Chapters <span>{{ experience.chapterCount }}</span></a
      >
      <a
        [routerLink]="['/studio/experiences', experience.id, 'characters']"
        routerLinkActive="active"
        ariaCurrentWhenActive="page"
        >Characters <span>{{ experience.characterCount }}</span></a
      >
      <a
        [routerLink]="['/studio/experiences', experience.id, 'graph']"
        routerLinkActive="active"
        ariaCurrentWhenActive="page"
        >Story graph</a
      >
      <a
        [routerLink]="['/studio/experiences', experience.id, 'publishing']"
        routerLinkActive="active"
        ariaCurrentWhenActive="page"
        >Publishing</a
      >
    </nav>`,
  styles: `
    :host {
      display: block;
      margin-bottom: var(--space-6);
    }
    .back {
      display: inline-block;
      color: var(--text-secondary);
      font-size: var(--font-sm);
      margin-bottom: var(--space-5);
    }
    header {
      display: flex;
      gap: var(--space-4);
      justify-content: space-between;
      align-items: center;
      margin-bottom: var(--space-5);
    }
    h1 {
      font-size: clamp(1.5rem, 3vw, 2rem);
      overflow-wrap: anywhere;
      margin-top: var(--space-2);
    }
    .status {
      border: 1px solid var(--color-border);
      border-radius: var(--radius-sm);
      padding: var(--space-1) var(--space-3);
      font-size: var(--font-xs);
      color: var(--accent);
    }
    nav {
      display: flex;
      flex-wrap: wrap;
      gap: var(--space-5);
      border-bottom: 1px solid var(--color-border);
    }
    nav a {
      padding: var(--space-3) 0;
      border-bottom: 2px solid transparent;
      font-size: var(--font-sm);
      color: var(--text-secondary);
    }
    nav a.active {
      border-color: var(--accent);
      color: var(--text-primary);
    }
    nav span {
      margin-left: var(--space-2);
    }
  `,
})
export class WorkspaceNav {
  @Input({ required: true }) experience!: StudioExperience;
}
