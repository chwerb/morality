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
import { ExperienceInput, ExperienceSummary } from '../models/studio.models';
import { FieldError, trimmedMinLength, wholeNumber } from './form-validation';

@Component({
  selector: 'app-experience-form',
  imports: [ReactiveFormsModule, FieldError],
  styleUrl: '../studio-page.css',
  template: ` <form
    [formGroup]="form"
    (ngSubmit)="submit()"
    aria-label="Experience details"
    novalidate
  >
    <fieldset class="form-fields" [disabled]="saving">
      <div class="form-group">
        <label class="form-label" for="experience-title">Title</label>
        <input
          #firstField
          class="form-control"
          id="experience-title"
          formControlName="title"
          maxlength="120"
          [attr.aria-invalid]="invalid('title')"
          aria-describedby="title-error"
          required
        />
        <app-field-error [control]="form.controls.title" label="Title" errorId="title-error" />
      </div>
      <div class="form-group">
        <label class="form-label" for="experience-summary">Short summary</label>
        <textarea
          class="form-control"
          id="experience-summary"
          formControlName="summary"
          maxlength="280"
          rows="3"
          [attr.aria-invalid]="invalid('summary')"
          aria-describedby="summary-hint summary-error"
          required
        ></textarea>
        <p class="form-hint" id="summary-hint">Introduce the narrative in 10–280 characters.</p>
        <app-field-error
          [control]="form.controls.summary"
          label="Summary"
          errorId="summary-error"
        />
      </div>
      <div class="form-group">
        <label class="form-label" for="experience-description"
          >Description <span class="text-muted">(optional)</span></label
        >
        <textarea
          class="form-control"
          id="experience-description"
          formControlName="description"
          maxlength="5000"
          rows="5"
          [attr.aria-invalid]="invalid('description')"
          aria-describedby="description-error"
        ></textarea>
        <app-field-error
          [control]="form.controls.description"
          label="Description"
          errorId="description-error"
        />
      </div>
      <div class="grid grid-2">
        <div class="form-group">
          <label class="form-label" for="experience-theme">Philosophical theme</label>
          <input
            class="form-control"
            id="experience-theme"
            formControlName="theme"
            maxlength="80"
            placeholder="e.g. Justice & loyalty"
            [attr.aria-invalid]="invalid('theme')"
            aria-describedby="theme-error"
            required
          />
          <app-field-error [control]="form.controls.theme" label="Theme" errorId="theme-error" />
        </div>
        <div class="form-group">
          <label class="form-label" for="experience-duration">Estimated duration (minutes)</label>
          <input
            class="form-control"
            id="experience-duration"
            type="number"
            min="1"
            max="240"
            step="1"
            formControlName="estimatedMinutes"
            [attr.aria-invalid]="invalid('estimatedMinutes')"
            aria-describedby="duration-error"
            required
          />
          <app-field-error
            [control]="form.controls.estimatedMinutes"
            label="Duration"
            errorId="duration-error"
          />
        </div>
      </div>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit">
          {{ saving ? 'Saving…' : value ? 'Save changes' : 'Create experience' }}
        </button>
        <button class="btn btn-outline" type="button" (click)="cancelled.emit()">Cancel</button>
      </div>
    </fieldset>
  </form>`,
})
export class ExperienceForm implements OnChanges, AfterViewInit {
  @Input() value: ExperienceInput | ExperienceSummary | null = null;
  @Input() saving = false;
  @Output() saved = new EventEmitter<ExperienceInput>();
  @Output() cancelled = new EventEmitter<void>();
  private readonly firstField = viewChild<ElementRef<HTMLInputElement>>('firstField');
  private previousValue: ExperienceInput | ExperienceSummary | null | undefined;
  readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', [Validators.required, trimmedMinLength(3), Validators.maxLength(120)]],
    summary: ['', [Validators.required, trimmedMinLength(10), Validators.maxLength(280)]],
    description: ['', Validators.maxLength(5000)],
    theme: ['', [Validators.required, trimmedMinLength(3), Validators.maxLength(80)]],
    estimatedMinutes: new FormControl<number | null>(20, [
      Validators.required,
      Validators.min(1),
      Validators.max(240),
      wholeNumber,
    ]),
  });
  ngOnChanges() {
    // Saving state changes must never reset the writer's unsaved values.
    if (this.value !== this.previousValue) {
      this.form.reset(
        this.value ?? { title: '', summary: '', description: '', theme: '', estimatedMinutes: 20 },
      );
      this.previousValue = this.value;
    }
  }
  ngAfterViewInit() {
    this.firstField()?.nativeElement.focus();
  }
  invalid(name: keyof typeof this.form.controls) {
    const control = this.form.controls[name];
    return control.touched && control.invalid;
  }
  submit() {
    if (this.saving) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const value = this.form.getRawValue();
    this.saved.emit({
      ...value,
      title: value.title.trim(),
      summary: value.summary.trim(),
      description: value.description.trim(),
      theme: value.theme.trim(),
      estimatedMinutes: value.estimatedMinutes!,
    });
  }
}
