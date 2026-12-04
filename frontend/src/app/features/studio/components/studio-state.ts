import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-studio-state',
  template: ` <section
    class="card state"
    [attr.role]="kind === 'error' ? 'alert' : 'status'"
    [attr.aria-busy]="kind === 'loading'"
  >
    <p class="eyebrow">
      {{
        kind === 'loading'
          ? 'Please wait'
          : kind === 'error'
            ? 'Unable to continue'
            : 'A place to begin'
      }}
    </p>
    <h2>{{ title }}</h2>
    <p class="text-muted">{{ description }}</p>
    @if (kind === 'error') {
      <button class="btn btn-outline" type="button" (click)="retry.emit()">Try again</button>
    }
    <ng-content />
  </section>`,
  styles: `
    .state {
      display: grid;
      justify-items: start;
      gap: var(--space-4);
      padding: var(--space-6);
    }
    h2 {
      font-size: var(--font-xl);
    }
  `,
})
export class StudioState {
  @Input() kind: 'loading' | 'empty' | 'error' = 'empty';
  @Input() title = '';
  @Input() description = '';
  @Output() retry = new EventEmitter<void>();
}
