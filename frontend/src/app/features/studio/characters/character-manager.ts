import { Component, effect, inject, signal } from '@angular/core';
import { TitleCasePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CharacterForm } from '../components/character-form';
import { StudioState } from '../components/studio-state';
import { WorkspaceNav } from '../components/workspace-nav';
import { CharacterInput, StudioCharacter } from '../models/studio.models';
import { StudioWorkspaceState } from '../services/studio-workspace-state';

@Component({
  selector: 'app-character-manager',
  imports: [TitleCasePipe, RouterLink, CharacterForm, StudioState, WorkspaceNav],
  providers: [StudioWorkspaceState],
  templateUrl: './character-manager.html',
  styleUrls: ['../studio-page.css', './character-manager.css'],
})
export class CharacterManager {
  readonly state = inject(StudioWorkspaceState);
  readonly editor = signal<StudioCharacter | null | undefined>(undefined);
  constructor() {
    effect(() => {
      if (this.state.loading()) this.editor.set(undefined);
    });
  }
  open(character: StudioCharacter | null) {
    this.state.actionError.set('');
    this.state.notice.set('');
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
}
