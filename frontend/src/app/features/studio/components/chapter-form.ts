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
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ChapterInput } from '../models/studio.models';
import { FieldError, trimmedMinLength } from './form-validation';

@Component({
  selector: 'app-chapter-form',
  imports: [ReactiveFormsModule, FieldError],
  styleUrl: '../studio-page.css',
  template: ` <form
    [formGroup]="form"
    (ngSubmit)="submit()"
    aria-label="Chapter details"
    novalidate
  >
    <fieldset class="form-fields" [disabled]="saving">
      <div class="form-group">
        <label class="form-label" for="chapter-title">Chapter title</label>
        <input
          #firstField
          class="form-control"
          id="chapter-title"
          formControlName="title"
          maxlength="120"
          [attr.aria-invalid]="form.controls.title.touched && form.controls.title.invalid"
          aria-describedby="chapter-title-error"
          required
        />
        <app-field-error
          [control]="form.controls.title"
          label="Title"
          errorId="chapter-title-error"
        />
      </div>
      <div class="form-group">
        <label class="form-label" for="chapter-description"
          >Description <span class="text-muted">(optional)</span></label
        >
        <textarea
          class="form-control"
          id="chapter-description"
          formControlName="description"
          maxlength="1000"
          rows="3"
          [attr.aria-invalid]="
            form.controls.description.touched && form.controls.description.invalid
          "
          aria-describedby="chapter-description-error"
        ></textarea>
        <app-field-error
          [control]="form.controls.description"
          label="Description"
          errorId="chapter-description-error"
        />
      </div>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit">
          {{ saving ? 'Saving…' : value ? 'Save changes' : 'Add chapter' }}
        </button>
        <button class="btn btn-outline" type="button" (click)="cancelled.emit()">Cancel</button>
      </div>
    </fieldset>
  </form>`,
})
export class ChapterForm implements OnChanges, AfterViewInit {
  @Input() value: ChapterInput | null = null;
  @Input() saving = false;
  @Output() saved = new EventEmitter<ChapterInput>();
  @Output() cancelled = new EventEmitter<void>();
  private readonly firstField = viewChild<ElementRef<HTMLInputElement>>('firstField');
  private previousValue: ChapterInput | null | undefined;
  readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', [Validators.required, trimmedMinLength(3), Validators.maxLength(120)]],
    description: ['', Validators.maxLength(1000)],
  });
  ngOnChanges() {
    if (this.value !== this.previousValue) {
      this.form.reset(this.value ?? { title: '', description: '' });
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
    this.saved.emit({ title: value.title.trim(), description: value.description.trim() });
  }
}
