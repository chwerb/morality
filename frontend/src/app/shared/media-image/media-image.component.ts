import {
  Component,
  inject,
  Input,
  OnChanges,
  OnDestroy,
  signal,
  SimpleChanges,
} from '@angular/core';
import { Subscription } from 'rxjs';
import { MediaService } from '../../core/media/media.service';

@Component({
  selector: 'app-media-image',
  template: `
    @if (url(); as src) {
      <img [src]="src" [alt]="alt" (error)="unavailable()" />
    } @else if (failed()) {
      <span>Image unavailable</span>
    } @else {
      <span>Loading image…</span>
    }
  `,
  styles: `
    :host {
      display: grid;
      place-items: center;
      background: var(--background);
      color: var(--text-secondary);
      font-size: var(--font-sm);
      overflow: hidden;
    }
    img {
      width: 100%;
      height: 100%;
      min-height: 0;
      object-fit: var(--media-image-fit, contain);
    }
  `,
})
export class MediaImageComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) experienceId!: string;
  @Input({ required: true }) mediaId!: string;
  @Input() alt = '';

  private readonly media = inject(MediaService);
  private request?: Subscription;
  readonly url = signal<string | null>(null);
  readonly failed = signal(false);

  ngOnChanges(changes: SimpleChanges): void {
    if (!changes['experienceId'] && !changes['mediaId']) return;
    this.request?.unsubscribe();
    this.releaseUrl();
    this.failed.set(false);
    this.request = this.media.content(this.experienceId, this.mediaId).subscribe({
      next: (blob) => this.url.set(URL.createObjectURL(blob)),
      error: () => this.unavailable(),
    });
  }

  unavailable(): void {
    this.releaseUrl();
    this.failed.set(true);
  }

  ngOnDestroy(): void {
    this.request?.unsubscribe();
    this.releaseUrl();
  }

  private releaseUrl(): void {
    const current = this.url();
    if (current) URL.revokeObjectURL(current);
    this.url.set(null);
  }
}
