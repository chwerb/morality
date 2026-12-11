import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';

interface HistoryEntry {
  sessionId: string;
  title: string;
  status: 'IN_PROGRESS' | 'COMPLETED';
}

@Component({
  selector: 'app-journey',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="container section">
      <h1>The stories you carry.</h1>
      @if (history.isLoading()) {
        <p role="status">Loading your journeys...</p>
      } @else if (history.error()) {
        <p role="alert">Could not load your journeys.</p>
        <button type="button" class="btn btn-outline" (click)="history.reload()">Try again</button>
      } @else if (history.hasValue()) {
        @for (entry of history.value(); track entry.sessionId) {
          <article class="journey-entry">
            <div>
              <h2>{{ entry.title }}</h2>
              <p class="text-muted">
                {{ entry.status === 'COMPLETED' ? 'Completed' : 'In progress' }}
              </p>
            </div>
            <a
              class="btn btn-outline"
              [routerLink]="['/play', entry.sessionId]"
              [attr.aria-label]="
                (entry.status === 'COMPLETED' ? 'View ending for ' : 'Resume ') + entry.title
              "
            >
              {{ entry.status === 'COMPLETED' ? 'View ending' : 'Resume' }}
            </a>
          </article>
        } @empty {
          <p>You have not started an experience yet.</p>
        }
      }
      <a class="btn btn-primary" routerLink="/experiences">Explore experiences</a>
    </section>
  `,
  styles: `
    .journey-entry {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: var(--space-4);
      padding-block: var(--space-4);
      border-bottom: 1px solid var(--color-border);
    }
    section > .btn {
      margin-top: var(--space-6);
    }
  `,
})
export class Journey {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  readonly history = rxResource({
    params: () => this.auth.account()?.id,
    stream: () => this.http.get<HistoryEntry[]>(`${this.auth.apiUrl}/narrative/sessions`),
  });
}
