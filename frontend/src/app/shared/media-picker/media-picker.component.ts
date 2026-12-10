import { Component, EventEmitter, Input, Output } from '@angular/core';
import { MediaAsset } from '../../core/media/media.service';
import { MediaGalleryComponent } from './media-gallery.component';

@Component({
  selector: 'app-media-picker',
  imports: [MediaGalleryComponent],
  template: `
    <section aria-label="Select an image">
      <header>
        <h2>Select an image</h2>
        <button type="button" class="btn btn-outline" (click)="cancelled.emit()">Cancel</button>
      </header>
      <app-media-gallery
        [experienceId]="experienceId"
        [selectedMediaId]="selectedMediaId"
        actionLabel="Select"
        (assetChosen)="mediaSelected.emit($event)"
      />
    </section>
  `,
  styles: `
    :host {
      display: block;
    }
    header {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: var(--space-3);
      margin-bottom: var(--space-4);
    }
  `,
})
export class MediaPickerComponent {
  @Input({ required: true }) experienceId!: string;
  @Input() selectedMediaId: string | null = null;
  @Output() readonly mediaSelected = new EventEmitter<MediaAsset>();
  @Output() readonly cancelled = new EventEmitter<void>();
}
