import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { MediaAsset, MediaService } from '../../core/media/media.service';
import { MediaImageComponent } from '../media-image/media-image.component';

@Component({
  selector: 'app-media-gallery',
  imports: [DecimalPipe, MediaImageComponent],
  template: `
    <div class="form-group">
      <label class="form-label">
        Search images
        <input
          type="search"
          class="form-control"
          placeholder="Filename or format"
          (input)="query.set($event.target.value)"
        />
      </label>
    </div>
    @if (state() === 'loading') {
      <p role="status">Loading images…</p>
    } @else if (state() === 'error') {
      <p role="alert">Could not load images for this experience.</p>
      <button type="button" class="btn btn-outline" (click)="reload()">Try again</button>
    } @else {
      <div class="assets">
        @for (asset of filtered(); track asset.id) {
          <article class="card asset" [class.selected]="asset.id === selectedMediaId()">
            @defer (on viewport) {
              <app-media-image [experienceId]="asset.experienceId" [mediaId]="asset.id" />
            } @placeholder {
              <div class="image-placeholder" aria-hidden="true"></div>
            }
            <h3>{{ asset.originalFilename }}</h3>
            <p class="text-muted">
              {{ asset.contentType }} · {{ asset.size / 1024 | number: '1.0-1' }} KiB
              @if (asset.id === selectedMediaId()) {
                · Selected
              }
            </p>
            <button
              type="button"
              class="btn btn-outline"
              [attr.aria-label]="actionLabel() + ' ' + asset.originalFilename"
              (click)="assetChosen.emit(asset)"
            >
              {{ actionLabel() }}
            </button>
          </article>
        } @empty {
          <p role="status">
            {{
              assets().length ? 'No images match your search.' : 'No images in this experience yet.'
            }}
          </p>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
    }
    .form-group {
      max-width: 28rem;
    }
    .form-control {
      margin-top: var(--space-2);
    }
    .assets {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 16rem), 1fr));
      gap: var(--space-4);
    }
    .asset {
      display: grid;
      align-content: start;
      gap: var(--space-3);
      min-width: 0;
    }
    .asset.selected {
      border-color: var(--accent);
    }
    .asset h3 {
      font-size: var(--font-base);
      overflow-wrap: anywhere;
    }
    .asset p {
      font-size: var(--font-sm);
    }
    .asset .btn {
      justify-self: start;
    }
    app-media-image,
    .image-placeholder {
      aspect-ratio: 29 / 19;
      min-width: 0;
      border: 1px solid var(--color-border);
      --media-image-fit: cover;
    }
  `,
})
export class MediaGalleryComponent {
  readonly experienceId = input.required<string>();
  readonly selectedMediaId = input<string | null>(null);
  readonly actionLabel = input.required<string>();
  readonly assetChosen = output<MediaAsset>();

  private readonly media = inject(MediaService);
  private readonly revision = signal(0);
  readonly assets = signal<MediaAsset[]>([]);
  readonly state = signal<'loading' | 'ready' | 'error'>('loading');
  readonly query = signal('');
  readonly filtered = computed(() => {
    const search = this.query().trim().toLowerCase();
    return this.assets().filter((asset) =>
      `${asset.originalFilename} ${asset.contentType}`.toLowerCase().includes(search),
    );
  });

  constructor() {
    effect((onCleanup) => {
      const experienceId = this.experienceId();
      this.revision();
      this.state.set('loading');
      this.assets.set([]);
      const request = this.media.list(experienceId).subscribe({
        next: (assets) => {
          this.assets.set(assets);
          this.state.set('ready');
        },
        error: () => this.state.set('error'),
      });
      onCleanup(() => request.unsubscribe());
    });
  }

  reload(): void {
    this.revision.update((revision) => revision + 1);
  }
}
