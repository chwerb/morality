import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-studio-account',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (auth.account(); as account) {
      <div class="account" aria-label="Current writer account">
        <div class="identity">
          <strong>{{ account.displayName }}</strong>
          <span>{{ account.email }} · {{ account.role }}</span>
        </div>
        <button type="button" class="btn btn-outline" (click)="auth.logout()">Sign out</button>
      </div>
    }
  `,
  styles: `
    .account {
      display: flex;
      align-items: center;
      gap: var(--space-4);
    }
    .identity {
      display: flex;
      flex-direction: column;
      overflow-wrap: anywhere;
    }
    strong {
      font-size: var(--font-sm);
      font-weight: 600;
    }
    span {
      color: var(--text-secondary);
      font-size: var(--font-xs);
    }
    button {
      flex-shrink: 0;
    }
    @media (max-width: 480px) {
      .account {
        flex-wrap: wrap;
      }
    }
  `,
})
export class StudioAccount {
  protected readonly auth = inject(AuthService);
}
