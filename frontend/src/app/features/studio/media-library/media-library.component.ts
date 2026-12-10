import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse, HttpEventType } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { MediaAsset, MediaService } from '../../../core/media/media.service';
import { MediaImageComponent } from '../../../shared/media-image/media-image.component';
import { MediaGalleryComponent } from '../../../shared/media-picker/media-gallery.component';
import { ExperienceSummary } from '../models/studio.models';
import { STUDIO_DATA, studioErrorMessage } from '../services/studio-data';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif'];
const MAX_BYTES = 10 * 1024 * 1024;

@Component({
  selector: 'app-media-library',
  imports: [DatePipe, DecimalPipe, RouterLink, MediaGalleryComponent, MediaImageComponent],
  styleUrls: ['../studio-page.css', './media-library.component.css'],
  templateUrl: './media-library.component.html',
})
export class MediaLibraryComponent {
  private readonly studio = inject(STUDIO_DATA);
  private readonly media = inject(MediaService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly gallery = viewChild(MediaGalleryComponent);
  private readonly previewDialog =
    viewChild.required<ElementRef<HTMLDialogElement>>('previewDialog');

  readonly experiences = signal<ExperienceSummary[]>([]);
  readonly experienceId = signal('');
  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly uploading = signal(false);
  readonly progress = signal<number | null>(null);
  readonly filename = signal('');
  readonly uploadError = signal('');
  readonly statusMessage = signal('');
  readonly dragOver = signal(false);
  readonly preview = signal<MediaAsset | null>(null);
  readonly confirmDelete = signal(false);
  readonly deleting = signal(false);
  readonly deleteError = signal('');
  readonly acceptedTypes = IMAGE_TYPES.join(',');

  constructor() {
    this.loadExperiences();
  }

  loadExperiences(): void {
    this.loading.set(true);
    this.loadError.set('');
    this.studio
      .listExperiences()
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: (experiences) => {
          this.experiences.set(experiences);
          this.experienceId.set(experiences[0]?.id ?? '');
        },
        error: (error) => this.loadError.set(studioErrorMessage(error)),
      });
  }

  selectExperience(experienceId: string): void {
    this.experienceId.set(experienceId);
    this.uploadError.set('');
    this.statusMessage.set('');
  }

  chooseFile(input: HTMLInputElement): void {
    this.upload(input.files);
    input.value = '';
  }

  drag(event: DragEvent): void {
    event.preventDefault();
    this.dragOver.set(!this.uploading() && !!event.dataTransfer?.types.includes('Files'));
  }

  drop(event: DragEvent): void {
    event.preventDefault();
    this.dragOver.set(false);
    this.upload(event.dataTransfer?.files ?? null);
  }

  openPreview(asset: MediaAsset): void {
    this.preview.set(asset);
    this.confirmDelete.set(false);
    this.deleteError.set('');
    this.previewDialog().nativeElement.showModal();
  }

  closePreview(): void {
    this.previewDialog().nativeElement.close();
    this.preview.set(null);
  }

  cancelPreview(event: Event): void {
    if (this.deleting()) event.preventDefault();
  }

  deleteAsset(asset: MediaAsset): void {
    if (this.deleting()) return;
    this.deleting.set(true);
    this.deleteError.set('');
    this.media
      .delete(asset.experienceId, asset.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.deleting.set(false)),
      )
      .subscribe({
        next: () => {
          this.closePreview();
          this.statusMessage.set(`Deleted ${asset.originalFilename}.`);
          this.gallery()?.reload();
        },
        error: (error: unknown) => {
          this.deleteError.set(
            error instanceof HttpErrorResponse && error.status === 409
              ? 'This image is still referenced by story content. Remove those references before deleting it.'
              : studioErrorMessage(error),
          );
        },
      });
  }

  private upload(files: FileList | null): void {
    const experienceId = this.experienceId();
    if (!experienceId || !files?.length || this.uploading()) return;
    this.uploadError.set('');
    this.statusMessage.set('');
    if (files.length !== 1) {
      this.uploadError.set('Choose one image at a time.');
      return;
    }
    const file = files[0];
    if (!file.size || file.size > MAX_BYTES) {
      this.uploadError.set('Choose a non-empty image no larger than 10 MiB.');
      return;
    }
    if (file.type ? !IMAGE_TYPES.includes(file.type) : !/\.(jpe?g|png|gif)$/i.test(file.name)) {
      this.uploadError.set('Choose a PNG, JPEG, or GIF image.');
      return;
    }

    this.uploading.set(true);
    this.progress.set(null);
    this.filename.set(file.name);
    this.media
      .upload(experienceId, file)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.uploading.set(false)),
      )
      .subscribe({
        next: (event) => {
          if (event.type === HttpEventType.UploadProgress && event.total) {
            this.progress.set(Math.min(100, Math.round((100 * event.loaded) / event.total)));
          }
          if (event.type === HttpEventType.Response) {
            this.statusMessage.set(`Uploaded ${event.body?.originalFilename ?? file.name}.`);
            this.gallery()?.reload();
          }
        },
        error: (error: unknown) => {
          if (error instanceof HttpErrorResponse && error.status === 413) {
            this.uploadError.set('The upload exceeds the 10 MiB file limit.');
          } else if (error instanceof HttpErrorResponse && error.status === 415) {
            this.uploadError.set(
              'The server could not decode a supported PNG, JPEG, or GIF image.',
            );
          } else {
            this.uploadError.set(studioErrorMessage(error));
          }
        },
      });
  }
}
