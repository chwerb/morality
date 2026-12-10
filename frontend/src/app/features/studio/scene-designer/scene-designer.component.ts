import { Component, computed, DestroyRef, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize, forkJoin, Observable, Subject, takeUntil } from 'rxjs';
import { MediaAsset, MediaService } from '../../../core/media/media.service';
import { MediaPickerComponent } from '../../../shared/media-picker/media-picker.component';
import {
  RenderedSceneBlock,
  SceneRendererComponent,
} from '../../../shared/scene-renderer/scene-renderer.component';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { trimmedMinLength } from '../components/form-validation';
import { WorkspaceNav } from '../components/workspace-nav';
import type { Appearance, Scene } from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';
import { STUDIO_DATA, studioErrorMessage } from '../services/studio-data';
import {
  appearanceForm,
  AppearanceFieldsComponent,
  readAppearance,
} from './appearance-fields.component';
import {
  BLOCK_TYPES,
  BlockInput,
  BlockType,
  SceneBlock,
} from '../../../core/narrative/scene-block.models';
import { SceneAddress, SceneDesignerService } from './scene-designer.service';

const NEW_BLOCK = 'unsaved-block';

function appearanceValues(appearance?: Appearance | null) {
  return {
    backgroundColor: appearance?.backgroundColor ?? '',
    textColor: appearance?.textColor ?? '',
    alignment: appearance?.alignment ?? '',
    fontSize: appearance?.fontSize ?? null,
    spacing: appearance?.spacing ?? null,
  } as const;
}

@Component({
  selector: 'app-scene-designer',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    WorkspaceNav,
    SceneRendererComponent,
    MediaPickerComponent,
    AppearanceFieldsComponent,
    StudioConfirmDialog,
  ],
  templateUrl: './scene-designer.component.html',
  styleUrls: ['../studio-page.css', './scene-designer.component.css'],
})
export class SceneDesignerComponent {
  private readonly api = inject(SceneDesignerService);
  private readonly studio = inject(STUDIO_DATA);
  private readonly media = inject(MediaService);
  private readonly destroy = inject(DestroyRef);
  private readonly resetRequest = new Subject<void>();

  protected readonly address = signal<SceneAddress | null>(null);
  protected readonly scene = signal<Scene | null>(null);
  protected readonly experience = signal<StudioExperience | null>(null);
  protected readonly blocks = signal<SceneBlock[]>([]);
  protected readonly selected = signal<string | null>(null);
  protected readonly removeTarget = signal<SceneBlock | null>(null);
  protected readonly pickerOpen = signal(false);
  protected readonly mobile = signal(false);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly loadError = signal('');
  protected readonly error = signal('');
  protected readonly notice = signal('');
  protected readonly mediaError = signal(false);
  protected readonly blockTypes = BLOCK_TYPES;
  protected readonly chapterTitle = computed(
    () =>
      this.experience()?.chapters.find((chapter) => chapter.id === this.scene()?.chapterId)?.title,
  );

  protected readonly sceneForm = new FormGroup({
    title: new FormControl('', {
      nonNullable: true,
      validators: [trimmedMinLength(1), Validators.maxLength(160)],
    }),
    appearance: appearanceForm(),
  });

  protected readonly blockForm = new FormGroup({
    type: new FormControl<BlockType>('TEXT', { nonNullable: true }),
    content: new FormControl('', { nonNullable: true, validators: Validators.maxLength(20000) }),
    characterId: new FormControl('', { nonNullable: true }),
    mediaAssetId: new FormControl<string | null>(null),
    appearance: appearanceForm(),
  });

  private readonly sceneChanges = toSignal(this.sceneForm.valueChanges);
  private readonly blockChanges = toSignal(this.blockForm.valueChanges);
  private readonly imageUrls = signal(new Map<string, string>());

  protected readonly sceneAppearance = computed(() => {
    this.sceneChanges();
    return readAppearance(this.sceneForm.controls.appearance);
  });

  private readonly previewBlocks = computed(() => {
    this.blockChanges();
    const blocks = this.blocks();
    const selected = this.selected();
    if (!selected) return blocks;
    const draft = { ...this.blockInput(), id: selected };
    return selected === NEW_BLOCK
      ? [...blocks, draft]
      : blocks.map((block) => (block.id === selected ? draft : block));
  });

  private readonly mediaIds = computed(
    () =>
      [
        ...new Set(
          this.previewBlocks()
            .filter((block) => block.type === 'IMAGE' && block.mediaAssetId)
            .map((block) => block.mediaAssetId!),
        ),
      ].sort(),
    { equal: (a, b) => a.length === b.length && a.every((id, index) => id === b[index]) },
  );

  protected readonly renderedBlocks = computed<RenderedSceneBlock[]>(() => {
    const names = new Map(this.experience()?.characters.map(({ id, name }) => [id, name]));
    return this.previewBlocks().map(
      ({ id, type, content, appearance, characterId, mediaAssetId }) => ({
        id,
        type,
        content,
        appearance,
        speaker: characterId ? names.get(characterId) : undefined,
        imageUrl: mediaAssetId ? this.imageUrls().get(mediaAssetId) : undefined,
      }),
    );
  });

  constructor() {
    inject(ActivatedRoute)
      .paramMap.pipe(takeUntilDestroyed())
      .subscribe((params) => {
        this.address.set({
          experienceId: params.get('experienceId')!,
          sceneId: params.get('sceneId')!,
        });
        this.reload();
      });

    effect((onCleanup) => {
      const address = this.address();
      const urls = new Map<string, string>();
      this.imageUrls.set(urls);
      this.mediaError.set(false);
      if (!address) return;

      const requests = this.mediaIds().map((id) =>
        this.media.content(address.experienceId, id).subscribe({
          next: (blob) => {
            const url = URL.createObjectURL(blob);
            urls.set(id, url);
            this.imageUrls.set(new Map(urls));
          },
          error: () => this.mediaError.set(true),
        }),
      );
      onCleanup(() => {
        requests.forEach((request) => request.unsubscribe());
        urls.forEach((url) => URL.revokeObjectURL(url));
      });
    });
  }

  protected reload() {
    const address = this.address();
    if (!address) return;
    this.resetRequest.next();
    this.loading.set(true);
    this.loadError.set('');
    this.error.set('');
    this.notice.set('');
    this.scene.set(null);
    this.experience.set(null);
    this.blocks.set([]);
    this.removeTarget.set(null);
    this.closeBlock();

    forkJoin({
      scene: this.api.scene(address),
      blocks: this.api.blocks(address),
      experience: this.studio.getExperience(address.experienceId),
    })
      .pipe(
        takeUntil(this.resetRequest),
        takeUntilDestroyed(this.destroy),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: ({ scene, blocks, experience }) => {
          this.setScene(scene);
          this.blocks.set(blocks);
          this.experience.set(experience);
        },
        error: (error) => this.loadError.set(studioErrorMessage(error)),
      });
  }

  protected saveScene() {
    this.sceneForm.markAllAsTouched();
    const address = this.address();
    const scene = this.scene();
    if (!address || !scene || this.sceneForm.invalid || this.busy()) return;
    const title = this.sceneForm.controls.title.value.trim();
    const before = appearanceValues(scene.appearance);
    const after = this.sceneForm.controls.appearance.getRawValue();
    const appearance: Appearance = Object.fromEntries(
      (Object.keys(after) as (keyof Appearance)[])
        .filter((key) => after[key] !== before[key])
        .map((key) => [key, after[key] === '' ? null : after[key]]),
    );
    this.mutate(
      this.api.saveScene(address, { title: title === scene.title ? undefined : title, appearance }),
      (scene) => this.setScene(scene),
      'Scene saved.',
    );
  }

  protected openBlock(type: BlockType, block?: SceneBlock) {
    this.blockForm.reset({
      type,
      content: block?.content ?? '',
      characterId: block?.characterId ?? '',
      mediaAssetId: block?.mediaAssetId ?? null,
      appearance: appearanceValues(block?.appearance),
    });
    this.error.set('');
    this.notice.set('');
    this.selected.set(block?.id ?? NEW_BLOCK);
  }

  protected closeBlock() {
    this.selected.set(null);
    this.pickerOpen.set(false);
  }

  protected selectMedia(asset: MediaAsset) {
    this.blockForm.controls.mediaAssetId.setValue(asset.id);
    this.pickerOpen.set(false);
  }

  protected saveBlock() {
    this.blockForm.markAllAsTouched();
    const address = this.address();
    const selected = this.selected();
    if (!address || !selected || this.blockForm.invalid || this.busy()) return;
    const id = selected === NEW_BLOCK ? undefined : selected;
    this.mutate(
      this.api.saveBlock(address, this.blockInput(), id),
      (block) => {
        this.blocks.update((blocks) =>
          id ? blocks.map((item) => (item.id === id ? block : item)) : [...blocks, block],
        );
        this.closeBlock();
      },
      'Block saved.',
    );
  }

  protected move(index: number, direction: -1 | 1) {
    const address = this.address();
    const ids = this.blocks().map(({ id }) => id);
    const target = index + direction;
    if (!address || this.busy() || this.selected() || target < 0 || target >= ids.length) return;
    [ids[index], ids[target]] = [ids[target], ids[index]];
    this.mutate(
      this.api.reorder(address, ids),
      (blocks) => this.blocks.set(blocks),
      'Block order saved.',
    );
  }

  protected deleteBlock() {
    const address = this.address();
    const block = this.removeTarget();
    if (!address || !block || this.busy() || this.selected()) return;
    this.mutate(
      this.api.deleteBlock(address, block.id),
      () => {
        this.blocks.update((blocks) => blocks.filter(({ id }) => id !== block.id));
        this.removeTarget.set(null);
      },
      'Block removed.',
    );
  }

  private setScene(scene: Scene) {
    this.scene.set(scene);
    this.sceneForm.reset({ title: scene.title, appearance: appearanceValues(scene.appearance) });
  }

  private blockInput(): BlockInput {
    const { type, content, characterId, mediaAssetId, appearance } = this.blockForm.controls;
    const blocks = this.blocks();
    const existing = blocks.find(({ id }) => id === this.selected());
    return {
      type: type.value,
      content: type.value === 'DIVIDER' ? (existing?.content ?? null) : content.value || null,
      characterId:
        type.value === 'DIALOGUE' ? characterId.value || null : (existing?.characterId ?? null),
      mediaAssetId: type.value === 'IMAGE' ? mediaAssetId.value : (existing?.mediaAssetId ?? null),
      position: existing?.position ?? (blocks.at(-1)?.position ?? 0) + 1,
      appearance: readAppearance(appearance),
    };
  }

  private mutate<T>(request: Observable<T>, apply: (result: T) => void, notice: string) {
    this.error.set('');
    this.notice.set('');
    this.busy.set(true);
    request
      .pipe(
        takeUntil(this.resetRequest),
        takeUntilDestroyed(this.destroy),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (result) => {
          apply(result);
          this.notice.set(notice);
        },
        error: (error) => this.error.set(studioErrorMessage(error)),
      });
  }
}
