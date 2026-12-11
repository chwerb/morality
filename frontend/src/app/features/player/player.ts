import { HttpErrorResponse } from '@angular/common/http';
import {
  afterRenderEffect,
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  linkedSignal,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource, takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, map, switchMap } from 'rxjs';
import {
  NarrativeSession,
  NarrativeSessionService,
} from '../../core/narrative/narrative-session.service';
import {
  RenderedSceneBlock,
  SceneRendererComponent,
} from '../../shared/scene-renderer/scene-renderer.component';

@Component({
  imports: [RouterLink, SceneRendererComponent],
  selector: 'app-player',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './player.css',
  templateUrl: './player.html',
})
export class Player {
  private readonly api = inject(NarrativeSessionService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly params = toSignal(inject(ActivatedRoute).paramMap);
  protected readonly sessionId = computed(() => this.params()?.get('sessionId') ?? undefined);
  protected readonly current = rxResource({
    params: this.sessionId,
    stream: ({ params }) => this.api.current(params),
  });
  protected readonly session = computed(() =>
    this.current.hasValue() ? this.current.value() : undefined,
  );
  protected readonly pending = signal(false);
  protected readonly actionError = linkedSignal({ source: this.sessionId, computation: () => '' });
  private readonly imageUrls = signal<ReadonlyMap<string, string>>(new Map());
  private readonly failedImages = signal<ReadonlySet<string>>(new Set());
  private readonly heading = viewChild<ElementRef<HTMLHeadingElement>>('sceneHeading');
  protected readonly blocks = computed<RenderedSceneBlock[]>(() => {
    const scene = this.session()?.scene;
    if (!scene) return [];
    const speakers = new Map(scene.characters.map(({ id, name }) => [id, name]));
    return scene.blocks.map((block) => ({
      ...block,
      speaker: speakers.get(block.characterId ?? ''),
      imageUrl: this.failedImages().has(block.id)
        ? undefined
        : this.imageUrls().get(block.mediaAssetId ?? ''),
    }));
  });

  protected readonly errorStatus = computed(() => {
    const error = this.current.error();
    return error instanceof HttpErrorResponse ? error.status : undefined;
  });

  constructor() {
    afterRenderEffect(() => this.heading()?.nativeElement.focus());
    effect((onCleanup) => {
      const session = this.session();
      this.imageUrls.set(new Map());
      this.failedImages.set(new Set());
      if (!session) return;

      const ids = new Set(
        session.scene.blocks
          .filter((block) => block.type === 'IMAGE' && block.mediaAssetId)
          .map((block) => block.mediaAssetId!),
      );
      const urls: string[] = [];
      const subscriptions = [...ids].map((id) =>
        this.api.image(session.sessionId, id).subscribe({
          next: (blob) => {
            const url = URL.createObjectURL(blob);
            urls.push(url);
            this.imageUrls.update((images) => new Map(images).set(id, url));
          },
          error: () => {
            // A missing image does not prevent reading or advancing the current scene.
          },
        }),
      );
      onCleanup(() => {
        subscriptions.forEach((subscription) => subscription.unsubscribe());
        urls.forEach((url) => URL.revokeObjectURL(url));
      });
    });
  }

  protected imageUnavailable(blockId: string) {
    this.failedImages.update((failed) => new Set(failed).add(blockId));
  }

  protected retry() {
    if (this.current.isLoading()) return;
    this.actionError.set('');
    this.current.reload();
  }

  protected advance(session: NarrativeSession, choiceId?: string) {
    if (
      this.session() !== session ||
      this.pending() ||
      this.current.isLoading() ||
      session.status !== 'IN_PROGRESS'
    )
      return;
    if (
      choiceId === undefined
        ? !session.scene.canContinue
        : !session.scene.choices.some((choice) => choice.id === choiceId)
    )
      return;

    this.pending.set(true);
    this.actionError.set('');
    this.api
      .advance(session, choiceId)
      .pipe(
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (next) => {
          if (this.sessionId() === session.sessionId) this.current.value.set(next);
        },
        error: (error: unknown) => {
          if (this.sessionId() !== session.sessionId) return;
          // A failed response may follow a committed advance. Never replay the POST.
          this.actionError.set(
            error instanceof HttpErrorResponse && error.status === 409
              ? 'This visit is no longer current. Checking your saved progress.'
              : 'The action could not be confirmed. Check your saved scene before trying again.',
          );
          this.current.value.set(undefined);
          this.current.reload();
        },
      });
  }

  protected restart(session: NarrativeSession) {
    if (this.session() !== session || this.pending() || this.current.isLoading()) return;
    this.pending.set(true);
    this.actionError.set('');
    this.api
      .restart(session.sessionId)
      .pipe(
        switchMap((next) =>
          this.sessionId() === session.sessionId
            ? this.router.navigate(['/play', next.sessionId])
            : Promise.resolve(true),
        ),
        map((navigated) => {
          if (!navigated) throw new Error('Navigation canceled');
        }),
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        error: () =>
          this.actionError.set(
            'Could not open a new attempt. Check My journey before trying again.',
          ),
      });
  }
}
