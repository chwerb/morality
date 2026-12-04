import { Component, effect, inject, signal } from '@angular/core';
import { TitleCasePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CharacterForm } from '../components/character-form';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { StudioState } from '../components/studio-state';
import { WorkspaceNav } from '../components/workspace-nav';
import { CharacterInput, StudioCharacter } from '../models/studio.models';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-character-manager',
  imports: [
    TitleCasePipe,
    RouterLink,
    CharacterForm,
    StudioState,
    WorkspaceNav,
    StudioConfirmDialog,
  ],
  providers: [StudioWorkspaceState],
  templateUrl: './character-manager.html',
  styleUrls: ['../studio-page.css', './character-manager.css'],
})
export class CharacterManager {
  readonly state = inject(StudioWorkspaceState);
  readonly editor = signal<StudioCharacter | null | undefined>(undefined);
  readonly removing = signal<StudioCharacter | null>(null);
  constructor() {
    effect(() => {
      if (this.state.loading()) {
        this.editor.set(undefined);
        this.removing.set(null);
      }
    });
  }
  open(character: StudioCharacter | null) {
    this.state.actionError.set('');
    this.state.notice.set('');
    this.removing.set(null);
    this.editor.set(character);
  }
  save(input: CharacterInput) {
    const experience = this.state.experience();
    if (!experience || this.editor() === undefined) return;
    const character = this.editor();
    const request = character
      ? this.state.data.updateCharacter(experience.id, character.id, input)
      : this.state.data.createCharacter(experience.id, input);
    this.state.mutate(request, character ? 'Character updated.' : 'Character created.', () =>
      this.editor.set(undefined),
    );
  }
  confirmRemoval(character: StudioCharacter) {
    this.state.actionError.set('');
    this.state.notice.set('');
    this.removing.set(character);
  }
  remove() {
    const experience = this.state.experience();
    const character = this.removing();
    if (!experience || !character) return;
    this.state.mutate(
      this.state.data.deleteCharacter(experience.id, character.id),
      'Character removed.',
      () => this.removing.set(null),
    );
  }
}
