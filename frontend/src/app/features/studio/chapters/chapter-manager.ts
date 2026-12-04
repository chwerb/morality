import { Component, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ChapterForm } from '../components/chapter-form';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { StudioState } from '../components/studio-state';
import { WorkspaceNav } from '../components/workspace-nav';
import { Chapter, ChapterInput } from '../models/studio.models';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-chapter-manager',
  imports: [RouterLink, ChapterForm, StudioState, WorkspaceNav, StudioConfirmDialog],
  providers: [StudioWorkspaceState],
  templateUrl: './chapter-manager.html',
  styleUrls: ['../studio-page.css', './chapter-manager.css'],
})
export class ChapterManager {
  readonly state = inject(StudioWorkspaceState);
  readonly editor = signal<Chapter | null | undefined>(undefined);
  readonly removing = signal<Chapter | null>(null);
  constructor() {
    effect(() => {
      if (this.state.loading()) {
        this.editor.set(undefined);
        this.removing.set(null);
      }
    });
  }
  open(chapter: Chapter | null) {
    this.state.actionError.set('');
    this.state.notice.set('');
    this.removing.set(null);
    this.editor.set(chapter);
  }
  confirmRemoval(chapter: Chapter) {
    this.state.actionError.set('');
    this.state.notice.set('');
    this.removing.set(chapter);
  }
  save(input: ChapterInput) {
    const experience = this.state.experience();
    if (!experience || this.editor() === undefined) return;
    const chapter = this.editor();
    const request = chapter
      ? this.state.data.updateChapter(experience.id, chapter.id, input)
      : this.state.data.createChapter(experience.id, input);
    this.state.mutate(request, chapter ? 'Chapter updated.' : 'Chapter added.', () =>
      this.editor.set(undefined),
    );
  }
  move(index: number, direction: -1 | 1) {
    const experience = this.state.experience();
    if (!experience || index + direction < 0 || index + direction >= experience.chapters.length)
      return;
    const ids = experience.chapters.map((c) => c.id);
    [ids[index], ids[index + direction]] = [ids[index + direction], ids[index]];
    this.state.mutate(
      this.state.data.reorderChapters(experience.id, ids),
      'Chapter order updated.',
    );
  }
  remove() {
    const experience = this.state.experience();
    const chapter = this.removing();
    if (!experience || !chapter) return;
    this.state.mutate(
      this.state.data.deleteChapter(experience.id, chapter.id),
      'Chapter removed.',
      () => this.removing.set(null),
    );
  }
}
