import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { MediaService } from '../../../core/media/media.service';
import { SceneRendererComponent } from '../../../shared/scene-renderer/scene-renderer.component';
import type { StoryGraphResponse } from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';

@Component({
  selector: 'app-publication-preview',
  imports: [SceneRendererComponent],
  templateUrl: './publication-preview.html',
  styleUrl: '../studio-page.css',
})
export class PublicationPreview {
  readonly experience = input.required<StudioExperience>();
  readonly graph = input.required<StoryGraphResponse>();

  private readonly media = inject(MediaService);
  private readonly selectedId = signal<string | null>(null);
  private readonly imageUrls = signal(new Map<string, string>());

  protected readonly imageError = signal(false);
  protected readonly scene = computed(() =>
    this.graph().scenes.find(({ id }) => id === (this.selectedId() ?? this.graph().startSceneId)),
  );
  protected readonly chapterTitle = computed(
    () => this.experience().chapters.find(({ id }) => id === this.scene()?.chapterId)?.title,
  );
  protected readonly choices = computed(() =>
    this.graph()
      .choices.filter(({ sceneId }) => sceneId === this.scene()?.id)
      .sort((a, b) => a.position - b.position),
  );
  private readonly blocks = computed(() =>
    this.graph().blocks.filter(({ sceneId }) => sceneId === this.scene()?.id),
  );
  protected readonly blocksForRenderer = computed(() => {
    const names = new Map(this.experience().characters.map(({ id, name }) => [id, name]));
    return this.blocks().map((block) => ({
      ...block,
      speaker: block.characterId ? names.get(block.characterId) : undefined,
      imageUrl: block.mediaAssetId ? this.imageUrls().get(block.mediaAssetId) : undefined,
    }));
  });

  constructor() {
    effect((onCleanup) => {
      const experienceId = this.experience().id;
      const ids = new Set(
        this.blocks()
          .filter(({ type }) => type === 'IMAGE')
          .map(({ mediaAssetId }) => mediaAssetId),
      );
      const urls = new Map<string, string>();
      this.imageUrls.set(new Map());
      this.imageError.set(false);

      const requests = [...ids]
        .filter((id) => id !== null)
        .map((id) =>
          this.media.content(experienceId, id).subscribe({
            next: (blob) => {
              urls.set(id, URL.createObjectURL(blob));
              this.imageUrls.set(new Map(urls));
            },
            error: () => this.imageError.set(true),
          }),
        );
      onCleanup(() => {
        for (const request of requests) request.unsubscribe();
        for (const url of urls.values()) URL.revokeObjectURL(url);
      });
    });
  }

  protected hasScene(id: string | null) {
    return this.graph().scenes.some((scene) => scene.id === id);
  }

  protected goTo(id: string | null) {
    if (this.hasScene(id)) this.selectedId.set(id);
  }

  protected restart() {
    this.selectedId.set(null);
  }
}
