import { DatePipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ExperienceSummary } from '../models/studio.models';

@Component({
  selector: 'app-experience-card',
  imports: [DatePipe, RouterLink],
  template: ` <article class="card">
    <div class="card-top">
      <p class="eyebrow">{{ experience.theme || 'Theme not set' }}</p>
      <span class="status" [class.published]="experience.status === 'published'">{{
        experience.status === 'published' ? 'Published' : 'Draft'
      }}</span>
    </div>
    <h2>
      <a [routerLink]="['/studio/experiences', experience.id]">{{ experience.title }}</a>
    </h2>
    <p class="text-muted summary">{{ experience.summary || 'Summary not set' }}</p>
    <p class="meta">
      {{ experience.chapterCount }} chapters · {{ experience.characterCount }} characters ·
      {{
        experience.estimatedMinutes === null
          ? 'Duration not set'
          : experience.estimatedMinutes + ' min'
      }}
    </p>
    <footer>
      <span class="meta">Updated {{ experience.updatedAt | date: 'mediumDate' }}</span>
      <a
        class="open"
        [routerLink]="['/studio/experiences', experience.id]"
        [attr.aria-label]="'Open ' + experience.title"
        >Open workspace →</a
      >
    </footer>
  </article>`,
  styleUrls: ['../studio-page.css', './experience-card.css'],
})
export class ExperienceCard {
  @Input({ required: true }) experience!: ExperienceSummary;
}
