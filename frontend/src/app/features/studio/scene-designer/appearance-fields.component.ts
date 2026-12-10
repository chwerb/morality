import { Component, Input } from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { HEX_COLOR } from '../../../shared/scene-renderer/scene-renderer.component';
import { wholeNumber } from '../components/form-validation';
import type { Appearance } from '../models/story-builder.models';

const optionalInteger: ValidatorFn = (control) =>
  control.value == null ? null : wholeNumber(control);

export function appearanceForm() {
  return new FormGroup({
    backgroundColor: new FormControl('', {
      nonNullable: true,
      validators: Validators.pattern(HEX_COLOR),
    }),
    textColor: new FormControl('', {
      nonNullable: true,
      validators: Validators.pattern(HEX_COLOR),
    }),
    alignment: new FormControl<NonNullable<Appearance['alignment']> | ''>('', {
      nonNullable: true,
    }),
    fontSize: new FormControl<number | null>(null, [
      optionalInteger,
      Validators.min(10),
      Validators.max(96),
    ]),
    spacing: new FormControl<number | null>(null, [
      optionalInteger,
      Validators.min(0),
      Validators.max(128),
    ]),
  });
}

export function readAppearance(form: ReturnType<typeof appearanceForm>): Appearance | null {
  const { backgroundColor, textColor, alignment, fontSize, spacing } = form.getRawValue();
  const fields = {
    backgroundColor: backgroundColor || null,
    textColor: textColor || null,
    alignment: alignment || null,
    fontSize,
    spacing,
  };
  return Object.values(fields).some((value) => value !== null) ? fields : null;
}

@Component({
  selector: 'app-scene-appearance-fields',
  imports: [ReactiveFormsModule],
  template: `
    <div [formGroup]="form" class="fields">
      <p class="eyebrow">Appearance</p>
      <label class="form-label"
        >Background color
        <input
          class="form-control"
          formControlName="backgroundColor"
          placeholder="#0D0D0D"
          maxlength="7"
          [attr.aria-invalid]="form.controls.backgroundColor.invalid"
        />
      </label>
      <label class="form-label"
        >Text color
        <input
          class="form-control"
          formControlName="textColor"
          placeholder="#E9E4DA"
          maxlength="7"
          [attr.aria-invalid]="form.controls.textColor.invalid"
        />
      </label>
      <label class="form-label"
        >Alignment
        <select class="form-control" formControlName="alignment">
          <option value="">Default</option>
          <option value="LEFT">Left</option>
          <option value="CENTER">Center</option>
          <option value="RIGHT">Right</option>
        </select>
      </label>
      <label class="form-label"
        >Font size (10–96 px)
        <input
          class="form-control"
          type="number"
          formControlName="fontSize"
          min="10"
          max="96"
          step="1"
          [attr.aria-invalid]="form.controls.fontSize.invalid"
        />
      </label>
      <label class="form-label"
        >Spacing (0–128 px)
        <input
          class="form-control"
          type="number"
          formControlName="spacing"
          min="0"
          max="128"
          step="1"
          [attr.aria-invalid]="form.controls.spacing.invalid"
        />
      </label>
      @if (form.invalid && (form.dirty || form.touched)) {
        <p class="form-error" role="alert">
          Use #RRGGBB colors and whole numbers in the displayed ranges. Leave fields blank to use
          defaults.
        </p>
      }
      <button type="button" class="btn btn-outline" (click)="reset()">Reset style</button>
    </div>
  `,
  styles: `
    .fields {
      display: grid;
      gap: var(--space-3);
    }
    .form-control {
      display: block;
      margin-top: var(--space-1);
    }
    .btn {
      justify-self: start;
    }
  `,
})
export class AppearanceFieldsComponent {
  @Input({ required: true }) form!: ReturnType<typeof appearanceForm>;

  protected reset() {
    this.form.reset();
    this.form.markAsDirty();
  }
}
