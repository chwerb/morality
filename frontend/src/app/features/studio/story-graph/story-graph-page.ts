import { NgTemplateOutlet } from '@angular/common';
import {
  afterNextRender,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin, Observable, switchMap } from 'rxjs';
import { StudioConfirmDialog } from '../components/confirm-dialog';
import { FieldError, trimmedMinLength } from '../components/form-validation';
import { WorkspaceNav } from '../components/workspace-nav';
import {
  Choice,
  ChoiceRequest,
  GraphValidation,
  Point,
  Scene,
  SceneRequest,
  SceneType,
  SCENE_TYPES,
  StoryGraph,
  ValidationIssue,
} from '../models/story-builder.models';
import { StudioExperience } from '../models/studio.models';
import { STUDIO_DATA, studioErrorMessage } from '../services/studio-data';
import { connections, NODE_HEIGHT, NODE_WIDTH, POSITION_LIMIT } from './graph-geometry';
import { StoryGraphApi } from './story-graph-api';
import { StoryGraphCanvas } from './story-graph-canvas';

const allowsNext = (type: SceneType) => type !== 'DECISION' && type !== 'ENDING';

@Component({
  selector: 'app-story-graph-page',
  imports: [
    NgTemplateOutlet,
    ReactiveFormsModule,
    RouterLink,
    FieldError,
    WorkspaceNav,
    StudioConfirmDialog,
    StoryGraphCanvas,
  ],
  templateUrl: './story-graph-page.html',
  styleUrls: ['../studio-page.css', './story-graph-page.css'],
})
export class StoryGraphPage {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(StoryGraphApi);
  private readonly studio = inject(STUDIO_DATA);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly destroy = inject(DestroyRef);
  private readonly injector = inject(Injector);
  private readonly canvas = viewChild(StoryGraphCanvas);
  private readonly inspector = viewChild<ElementRef<HTMLElement>>('inspector');
  private experienceId = '';
  private loadVersion = 0;

  readonly types = SCENE_TYPES;
  readonly positionLimit = POSITION_LIMIT;
  readonly experience = signal<StudioExperience | null>(null);
  readonly graph = signal<StoryGraph | null>(null);
  readonly selectedId = signal<string | null>(null);
  readonly creating = signal(false);
  readonly editingChoice = signal<Choice | 'new' | null>(null);
  readonly removing = signal<Scene | Choice | null>(null);
  readonly loading = signal(true);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  readonly validation = signal<GraphValidation | null>(null);

  readonly scenes = computed(() => this.graph()?.scenes ?? []);
  readonly byId = computed(() => new Map(this.scenes().map((scene) => [scene.id, scene])));
  readonly selected = computed(() => this.byId().get(this.selectedId() ?? ''));
  readonly choices = computed(() =>
    (this.graph()?.choices ?? [])
      .filter((choice) => choice.sceneId === this.selectedId())
      .sort((a, b) => a.position - b.position),
  );
  readonly edges = computed(() => {
    const graph = this.graph();
    return graph ? connections(graph) : [];
  });
  readonly incoming = computed(() =>
    this.edges().filter(
      (edge) => edge.targetId === this.selectedId() && edge.sourceId !== edge.targetId,
    ),
  );

  readonly sceneForm = this.fb.group({
    title: ['', [trimmedMinLength(1), Validators.maxLength(160)]],
    chapterId: ['', Validators.required],
    type: this.fb.control<SceneType>('NARRATIVE'),
    nextSceneId: [''],
    positionX: [
      0,
      [Validators.required, Validators.min(-POSITION_LIMIT), Validators.max(POSITION_LIMIT)],
    ],
    positionY: [
      0,
      [Validators.required, Validators.min(-POSITION_LIMIT), Validators.max(POSITION_LIMIT)],
    ],
  });
  readonly choiceForm = this.fb.group({
    label: ['', [trimmedMinLength(1), Validators.maxLength(500)]],
    destinationSceneId: [''],
  });

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroy)).subscribe((params) => {
      this.experienceId = params.get('experienceId') ?? '';
      this.reload();
    });
  }

  reload() {
    const version = ++this.loadVersion;
    this.graph.set(null);
    this.experience.set(null);
    this.selectedId.set(null);
    this.creating.set(false);
    this.editingChoice.set(null);
    this.removing.set(null);
    this.validation.set(null);
    this.busy.set(false);
    this.error.set('');
    this.notice.set('');
    this.loading.set(true);

    forkJoin({
      graph: this.api.graph(this.experienceId),
      experience: this.studio.getExperience(this.experienceId),
    })
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: ({ graph, experience }) => {
          if (version !== this.loadVersion) return;
          this.experience.set(experience);
          this.graph.set(graph);
          this.loading.set(false);
          const requestedScene = this.route.snapshot.queryParamMap.get('scene');
          if (requestedScene) {
            this.select(requestedScene);
            afterNextRender(() => this.canvas()?.center(requestedScene), {
              injector: this.injector,
            });
          }
        },
        error: (error: unknown) => {
          if (version !== this.loadVersion) return;
          this.error.set(studioErrorMessage(error));
          this.loading.set(false);
        },
      });
  }

  select(id: string, center = false) {
    if (this.busy()) return;
    const scene = this.byId().get(id);
    if (!scene) return;
    if (this.selectedId() !== id || this.creating()) {
      this.creating.set(false);
      this.editingChoice.set(null);
      this.selectedId.set(id);
      this.resetSceneForm(scene);
    }
    if (center) this.canvas()?.center(id);
  }

  addScene() {
    const chapterId = this.selected()?.chapterId ?? this.experience()?.chapters[0]?.id;
    if (this.busy() || !chapterId) return;
    const scenes = this.scenes();
    // Start beneath the selected scene (or at the top), then find a free row.
    const selected = this.selected();
    const positionX = selected?.positionX ?? 32;
    let positionY = selected ? Math.min(POSITION_LIMIT, selected.positionY + 115) : 30;
    while (
      positionY < POSITION_LIMIT &&
      scenes.some(
        (scene) =>
          Math.abs(scene.positionX - positionX) < NODE_WIDTH &&
          Math.abs(scene.positionY - positionY) < NODE_HEIGHT,
      )
    ) {
      positionY = Math.min(POSITION_LIMIT, positionY + 115);
    }
    this.selectedId.set(null);
    this.editingChoice.set(null);
    this.creating.set(true);
    this.sceneForm.reset({ chapterId, positionX, positionY });
  }

  cancelScene() {
    if (this.creating()) {
      this.creating.set(false);
    } else {
      const scene = this.selected();
      if (scene) this.resetSceneForm(scene);
    }
  }

  saveScene() {
    if (this.busy() || this.sceneForm.invalid) {
      this.sceneForm.markAllAsTouched();
      return;
    }
    const raw = this.sceneForm.getRawValue();
    const input = {
      ...raw,
      title: raw.title.trim(),
      nextSceneId: allowsNext(raw.type) ? raw.nextSceneId || null : null,
      appearance: null,
    };
    const scene = this.selected();
    if (!scene && this.creating()) {
      this.run(
        this.api.saveScene(this.experienceId, input),
        (saved) => {
          this.updateGraph((graph) => ({ ...graph, scenes: [...graph.scenes, saved] }));
          this.creating.set(false);
          this.selectedId.set(saved.id);
          this.resetSceneForm(saved);
          afterNextRender(() => this.canvas()?.center(saved.id), { injector: this.injector });
        },
        'Scene added.',
      );
    } else if (scene && this.sceneForm.dirty) {
      const controls = this.sceneForm.controls;
      const patch: Partial<SceneRequest> = {};
      if (controls.title.dirty) patch.title = input.title;
      if (controls.chapterId.dirty) patch.chapterId = input.chapterId;
      if (controls.type.dirty) patch.type = input.type;
      if (controls.nextSceneId.dirty) patch.nextSceneId = input.nextSceneId;
      if (controls.positionX.dirty) patch.positionX = input.positionX;
      if (controls.positionY.dirty) patch.positionY = input.positionY;
      this.updateScene(scene.id, patch, 'Scene saved.', true);
    }
  }

  moveScene(id: string, point: Point) {
    if (this.busy()) return;
    const scene = this.byId().get(id);
    if (!scene || (scene.positionX === point.positionX && scene.positionY === point.positionY))
      return;
    this.updateScene(id, point, 'Scene position saved.');
  }

  setStart(sceneId: string | null) {
    if (sceneId === this.graph()?.startSceneId) return;
    this.run(
      this.api.setStart(this.experienceId, sceneId),
      ({ startSceneId }) => {
        this.updateGraph((graph) => ({ ...graph, startSceneId }));
      },
      sceneId ? 'Start scene set.' : 'Start scene cleared.',
    );
  }

  editChoice(choice: Choice | 'new') {
    if (this.busy()) return;
    this.editingChoice.set(choice);
    this.choiceForm.reset(
      choice === 'new'
        ? {}
        : {
            label: choice.label,
            destinationSceneId: choice.destinationSceneId ?? '',
          },
    );
  }

  saveChoice() {
    if (this.busy() || this.choiceForm.invalid) {
      this.choiceForm.markAllAsTouched();
      return;
    }
    const scene = this.selected();
    const choice = this.editingChoice();
    if (!scene || !choice) return;
    const { label, destinationSceneId } = this.choiceForm.getRawValue();
    const position =
      choice === 'new' ? (this.choices().at(-1)?.position ?? 0) + 1 : choice.position;
    const input: ChoiceRequest = {
      label: label.trim(),
      position,
      destinationSceneId: destinationSceneId || null,
    };
    this.run(
      this.api.saveChoice(
        this.experienceId,
        scene.id,
        input,
        choice === 'new' ? undefined : choice.id,
      ),
      (saved) => {
        this.updateGraph((graph) => ({
          ...graph,
          choices: [...graph.choices.filter((item) => item.id !== saved.id), saved],
        }));
        this.editingChoice.set(null);
      },
      'Choice saved.',
    );
  }

  reorderChoice(index: number, direction: -1 | 1) {
    const scene = this.selected();
    const ids = this.choices().map((choice) => choice.id);
    const target = index + direction;
    if (!scene || index < 0 || index >= ids.length || target < 0 || target >= ids.length) return;
    [ids[index], ids[target]] = [ids[target], ids[index]];
    this.run(
      this.api.reorderChoices(this.experienceId, scene.id, ids),
      (choices) => {
        this.updateGraph((graph) => ({
          ...graph,
          choices: [...graph.choices.filter((item) => item.sceneId !== scene.id), ...choices],
        }));
      },
      'Choice order saved.',
    );
  }

  confirmRemoval(item: Scene | Choice) {
    this.error.set('');
    this.notice.set('');
    this.removing.set(item);
  }

  remove() {
    const target = this.removing();
    if (!target) return;
    if ('sceneId' in target) {
      this.run(
        this.api.deleteChoice(this.experienceId, target.sceneId, target.id),
        () => {
          this.updateGraph((graph) => ({
            ...graph,
            choices: graph.choices.filter((item) => item.id !== target.id),
          }));
          this.removing.set(null);
        },
        'Choice removed.',
      );
    } else {
      this.run(
        this.api.deleteScene(this.experienceId, target.id),
        () => {
          this.updateGraph((graph) => ({
            ...graph,
            startSceneId: graph.startSceneId === target.id ? null : graph.startSceneId,
            scenes: graph.scenes.filter((item) => item.id !== target.id),
            choices: graph.choices.filter((item) => item.sceneId !== target.id),
          }));
          this.selectedId.set(null);
          this.editingChoice.set(null);
          this.removing.set(null);
        },
        'Scene removed.',
      );
    }
  }

  validate() {
    this.run(this.api.validate(this.experienceId), (result) => this.validation.set(result));
  }

  openIssue(issue: ValidationIssue) {
    if (this.busy() || !issue.sceneId) return;
    this.select(issue.sceneId, true);
    afterNextRender(() => this.inspector()?.nativeElement.focus(), { injector: this.injector });
    if (['MISSING_CHOICE_DESTINATION', 'INVALID_CHOICE_DESTINATION'].includes(issue.code)) {
      const choice = this.choices().find((item) => item.id === issue.relatedId);
      if (choice) this.editChoice(choice);
    }
  }

  designerLink(sceneId: string) {
    return ['/studio/experiences', this.experienceId, 'scenes', sceneId];
  }

  private resetSceneForm(scene: Scene) {
    this.sceneForm.reset({ ...scene, nextSceneId: scene.nextSceneId ?? '' });
  }

  private updateScene(
    id: string,
    patch: Partial<SceneRequest>,
    message: string,
    resetForm = false,
  ) {
    const experienceId = this.experienceId;
    // Scene PUT replaces the whole record. Merge only intended fields into a fresh read so
    // designer appearance and other untouched fields are not taken from the canvas snapshot.
    const request = this.api.scene(experienceId, id).pipe(
      switchMap((latest) => {
        const { chapterId, title, type, positionX, positionY, nextSceneId, appearance } = latest;
        const input = {
          chapterId,
          title,
          type,
          positionX,
          positionY,
          nextSceneId: nextSceneId ?? null,
          appearance: appearance ?? null,
          ...patch,
        };
        if (!allowsNext(input.type)) input.nextSceneId = null;
        return this.api.saveScene(experienceId, input, id);
      }),
    );
    this.run(
      request,
      (saved) => {
        this.updateGraph((graph) => ({
          ...graph,
          scenes: graph.scenes.map((item) => (item.id === id ? saved : item)),
        }));
        if (resetForm || !this.sceneForm.dirty) {
          this.resetSceneForm(saved);
        } else {
          // Do not discard other unsaved metadata on a drag, but accept the saved position.
          for (const axis of ['positionX', 'positionY'] as const) {
            this.sceneForm.controls[axis].reset(saved[axis]);
          }
        }
      },
      message,
    );
  }

  private updateGraph(update: (graph: StoryGraph) => StoryGraph) {
    this.graph.update((graph) => graph && update(graph));
    this.validation.set(null);
  }

  private run<T>(request: Observable<T>, saved: (value: T) => void, message = '') {
    if (this.busy() || !this.graph()) return;
    const version = this.loadVersion;
    this.error.set('');
    this.notice.set('');
    this.busy.set(true);
    request.pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: (value) => {
        if (version !== this.loadVersion) return;
        saved(value);
        this.notice.set(message);
        this.busy.set(false);
      },
      error: (error: unknown) => {
        if (version !== this.loadVersion) return;
        this.error.set(studioErrorMessage(error));
        this.busy.set(false);
      },
    });
  }
}
