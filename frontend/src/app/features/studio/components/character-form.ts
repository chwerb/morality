import {
  AfterViewInit,
  Component,
  ElementRef,
  EventEmitter,
  inject,
  Input,
  OnChanges,
  Output,
  viewChild,
} from '@angular/core';
import { FormBuilder, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { CharacterInput, CharacterRole, StudioCharacter } from '../models/studio.models';
import { FieldError, trimmedMinLength } from './form-validation';

@Component({
  selector: 'app-character-form',
  imports: [ReactiveFormsModule, FieldError],
  styleUrl: '../studio-page.css',
  template: ` <form
    [formGroup]="form"
    (ngSubmit)="submit()"
    aria-label="Character details"
    novalidate
  >
    <fieldset class="form-fields" [disabled]="saving">
      <div class="grid grid-2">
        <div class="form-group">
          <label class="form-label" for="character-name">Name</label>
          <input
            #firstField
            class="form-control"
            id="character-name"
            formControlName="name"
            maxlength="80"
            [attr.aria-invalid]="form.controls.name.touched && form.controls.name.invalid"
            aria-describedby="character-name-error"
            required
          />
          <app-field-error
            [control]="form.controls.name"
            label="Name"
            errorId="character-name-error"
          />
        </div>
        <div class="form-group">
          <label class="form-label" for="character-role">Narrative role</label>
          <select
            class="form-control"
            id="character-role"
            formControlName="role"
            [attr.aria-invalid]="form.controls.role.touched && form.controls.role.invalid"
            aria-describedby="character-role-error"
            required
          >
            <option [ngValue]="null" disabled>Choose a narrative role</option>
            <option value="protagonist">Protagonist</option>
            <option value="supporting">Supporting</option>
            <option value="antagonist">Antagonist</option>
          </select>
          <app-field-error
            [control]="form.controls.role"
            label="Role"
            errorId="character-role-error"
          />
        </div>
      </div>
      <div class="form-group">
        <label class="form-label" for="character-description">Character description</label>
        <textarea
          class="form-control"
          id="character-description"
          formControlName="description"
          rows="5"
          maxlength="2000"
          [attr.aria-invalid]="
            form.controls.description.touched && form.controls.description.invalid
          "
          aria-describedby="character-hint character-description-error"
          required
        ></textarea>
        <p class="form-hint" id="character-hint">
          Describe their background, motivations and relationship to the narrative (10–2000
          characters).
        </p>
        <app-field-error
          [control]="form.controls.description"
          label="Description"
          errorId="character-description-error"
        />
      </div>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit">
          {{ saving ? 'Saving…' : value ? 'Save changes' : 'Create character' }}
        </button>
        <button class="btn btn-outline" type="button" (click)="cancelled.emit()">Cancel</button>
      </div>
    </fieldset>
  </form>`,
})
export class CharacterForm implements OnChanges, AfterViewInit {
  @Input() value: CharacterInput | StudioCharacter | null = null;
  @Input() saving = false;
  @Output() saved = new EventEmitter<CharacterInput>();
  @Output() cancelled = new EventEmitter<void>();
  private readonly firstField = viewChild<ElementRef<HTMLInputElement>>('firstField');
  private previousValue: CharacterInput | StudioCharacter | null | undefined;
  readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, trimmedMinLength(2), Validators.maxLength(80)]],
    role: new FormControl<CharacterRole | null>('supporting', [
      Validators.required,
      Validators.pattern(/^(protagonist|supporting|antagonist)$/),
    ]),
    description: ['', [Validators.required, trimmedMinLength(10), Validators.maxLength(2000)]],
  });
  ngOnChanges() {
    if (this.value !== this.previousValue) {
      this.form.reset(this.value ?? { name: '', role: 'supporting', description: '' });
      this.previousValue = this.value;
    }
  }
  ngAfterViewInit() {
    this.firstField()?.nativeElement.focus();
  }
  submit() {
    if (this.saving) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const value = this.form.getRawValue();
    this.saved.emit({
      ...value,
      role: value.role!,
      name: value.name.trim(),
      description: value.description.trim(),
    });
  }
}
