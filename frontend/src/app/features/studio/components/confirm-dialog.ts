import { DOCUMENT } from '@angular/common';
import {
  AfterViewInit,
  Component,
  ElementRef,
  EventEmitter,
  inject,
  Input,
  OnDestroy,
  Output,
  viewChild,
} from '@angular/core';

/** Native modal focus handling, styled with the existing Studio controls. */
@Component({
  selector: 'app-studio-confirm-dialog',
  styleUrl: '../studio-page.css',
  styles: `
    dialog {
      margin: auto;
      width: min(560px, calc(100% - var(--space-6)));
      max-height: calc(100dvh - var(--space-6));
      overflow: auto;
      color: var(--text-primary);
    }
    dialog::backdrop {
      background: rgb(0 0 0 / 65%);
    }
  `,
  template: `
    <dialog
      #dialog
      class="card"
      aria-labelledby="studio-confirm-title"
      aria-describedby="studio-confirm-description"
      [attr.aria-busy]="busy"
      (cancel)="cancel($event)"
      (keydown.escape)="cancel($event)"
    >
      <h2 id="studio-confirm-title">{{ title }}</h2>
      <p id="studio-confirm-description" class="text-muted">{{ description }}</p>
      @if (error) {
        <p class="notice error" role="alert">{{ error }}</p>
      }
      <div class="form-actions">
        <button
          class="btn btn-outline"
          type="button"
          autofocus
          [disabled]="busy"
          (click)="cancelled.emit()"
        >
          {{ cancelLabel }}
        </button>
        <button
          class="btn"
          [class.btn-danger]="confirmStyle === 'danger'"
          [class.btn-primary]="confirmStyle === 'primary'"
          type="button"
          [disabled]="busy"
          (click)="confirmed.emit()"
        >
          {{ busy ? busyLabel : confirmLabel }}
        </button>
      </div>
    </dialog>
  `,
})
export class StudioConfirmDialog implements AfterViewInit, OnDestroy {
  @Input() title = '';
  @Input() description = '';
  @Input() confirmLabel = 'Remove';
  @Input() busyLabel = 'Removing…';
  @Input() confirmStyle: 'danger' | 'primary' = 'danger';
  @Input() cancelLabel = 'Keep';
  @Input() busy = false;
  @Input() error = '';
  @Output() confirmed = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly previousFocus = inject(DOCUMENT).activeElement as HTMLElement | null;

  ngAfterViewInit() {
    this.dialog().nativeElement.showModal();
  }
  ngOnDestroy() {
    this.dialog().nativeElement.close();
    if (this.previousFocus?.isConnected) this.previousFocus.focus();
  }
  cancel(event: Event) {
    event.preventDefault();
    if (!this.busy) this.cancelled.emit();
  }
}
