import {
  afterNextRender,
  Component,
  computed,
  ElementRef,
  EventEmitter,
  Input,
  Output,
  signal,
  viewChild,
} from '@angular/core';
import { Point, Scene, StoryGraph } from '../models/story-builder.models';
import { boundedPosition, connections, edgePath, NODE_HEIGHT, NODE_WIDTH } from './graph-geometry';

interface Gesture {
  pointerId: number;
  originX: number;
  originY: number;
  x: number;
  y: number;
  scene?: Scene;
  moved: boolean;
}

@Component({
  selector: 'app-story-graph-canvas',
  templateUrl: './story-graph-canvas.html',
  styleUrl: './story-graph-canvas.css',
})
export class StoryGraphCanvas {
  @Input({ required: true }) set graph(value: StoryGraph) {
    this.data.set(value);
  }
  @Input() selectedId: string | null = null;
  @Input() busy = false;
  @Output() sceneSelected = new EventEmitter<string>();
  @Output() sceneMoved = new EventEmitter<{ id: string; point: Point }>();

  private readonly viewport = viewChild.required<ElementRef<HTMLElement>>('viewport');
  private readonly data = signal<StoryGraph>({ scenes: [], choices: [], startSceneId: null });
  private readonly preview = signal<{ id: string; point: Point } | null>(null);
  private gesture?: Gesture;
  private ignoreClick = false;

  readonly startId = computed(() => this.data().startSceneId);
  readonly zoom = signal(1);
  readonly pan = signal({ x: 0, y: 0 });
  readonly transform = computed(
    () => `translate(${this.pan().x}px, ${this.pan().y}px) scale(${this.zoom()})`,
  );
  readonly zoomPercent = computed(() => Math.round(this.zoom() * 1000) / 10);
  readonly scenes = computed(() => {
    const preview = this.preview();
    return this.data().scenes.map((scene) =>
      scene.id === preview?.id ? { ...scene, ...preview.point } : scene,
    );
  });
  readonly paths = computed(() => {
    const scenes = new Map(this.scenes().map((scene) => [scene.id, scene]));
    const pairs = new Map<string, number>();
    return connections(this.data()).flatMap((edge) => {
      const from = scenes.get(edge.sourceId);
      const to = scenes.get(edge.targetId);
      if (!from || !to) return [];
      const key = `${from.id}/${to.id}`;
      const index = pairs.get(key) ?? 0;
      pairs.set(key, index + 1);
      // Spread converging choices from the same source without changing traversal.
      const lane = index === 0 ? 0 : (index % 2 ? 1 : -1) * Math.min(80, Math.ceil(index / 2) * 12);
      return [{ ...edge, path: edgePath(from, to, lane, from.id === to.id) }];
    });
  });

  constructor() {
    afterNextRender(() => this.fit());
  }

  fit() {
    const scenes = this.scenes();
    if (!scenes.length) {
      this.zoom.set(1);
      this.pan.set({ x: 0, y: 0 });
      return;
    }
    const bounds = scenes.reduce(
      (box, scene) => ({
        left: Math.min(box.left, scene.positionX),
        top: Math.min(box.top, scene.positionY),
        right: Math.max(box.right, scene.positionX + NODE_WIDTH),
        bottom: Math.max(box.bottom, scene.positionY + NODE_HEIGHT),
      }),
      { left: Infinity, top: Infinity, right: -Infinity, bottom: -Infinity },
    );
    const { clientWidth, clientHeight } = this.viewport().nativeElement;
    const scale = Math.max(
      0.001,
      Math.min(
        1,
        clientWidth / (bounds.right - bounds.left + 160),
        clientHeight / (bounds.bottom - bounds.top + 110),
      ),
    );
    this.zoom.set(scale);
    this.pan.set({
      x: (clientWidth - (bounds.left + bounds.right) * scale) / 2,
      y: (clientHeight - (bounds.top + bounds.bottom) * scale) / 2,
    });
  }

  center(id: string) {
    const scene = this.scenes().find((item) => item.id === id);
    if (!scene) return;
    const { clientWidth, clientHeight } = this.viewport().nativeElement;
    const scale = Math.max(0.6, this.zoom());
    this.zoom.set(scale);
    this.pan.set({
      x: clientWidth / 2 - (scene.positionX + NODE_WIDTH / 2) * scale,
      y: clientHeight / 2 - (scene.positionY + NODE_HEIGHT / 2) * scale,
    });
  }

  zoomBy(factor: number) {
    const { clientWidth, clientHeight } = this.viewport().nativeElement;
    const old = this.zoom();
    const next = Math.max(0.001, Math.min(2, old * factor));
    const x = clientWidth / 2;
    const y = clientHeight / 2;
    this.pan.update((pan) => ({
      x: x - ((x - pan.x) * next) / old,
      y: y - ((y - pan.y) * next) / old,
    }));
    this.zoom.set(next);
  }

  panBy(x: number, y: number) {
    this.pan.update((pan) => ({ x: pan.x + x, y: pan.y + y }));
  }

  begin(event: PointerEvent, scene?: Scene) {
    if (scene) event.stopPropagation();
    if (!event.isPrimary || event.button !== 0 || this.gesture || (scene && this.busy)) return;
    this.ignoreClick = false;
    this.gesture = {
      pointerId: event.pointerId,
      originX: event.clientX,
      originY: event.clientY,
      x: scene?.positionX ?? this.pan().x,
      y: scene?.positionY ?? this.pan().y,
      scene,
      moved: false,
    };
  }

  move(event: PointerEvent) {
    const gesture = this.gesture;
    if (!gesture || gesture.pointerId !== event.pointerId) return;
    const dx = event.clientX - gesture.originX;
    const dy = event.clientY - gesture.originY;
    if (!gesture.moved) {
      if (Math.hypot(dx, dy) < 4) return;
      this.viewport().nativeElement.setPointerCapture(event.pointerId);
      gesture.moved = true;
    }
    if (gesture.scene) {
      this.preview.set({
        id: gesture.scene.id,
        point: {
          positionX: boundedPosition(gesture.x + dx / this.zoom()),
          positionY: boundedPosition(gesture.y + dy / this.zoom()),
        },
      });
    } else {
      this.pan.set({ x: gesture.x + dx, y: gesture.y + dy });
    }
  }

  end(event: PointerEvent, cancelled = false) {
    if (this.gesture?.pointerId !== event.pointerId) return;
    const preview = this.preview();
    this.ignoreClick = this.gesture.moved;
    this.gesture = undefined;
    this.preview.set(null);
    if (!cancelled && preview && !this.busy) {
      this.sceneSelected.emit(preview.id);
      this.sceneMoved.emit(preview);
    }
  }

  select(event: MouseEvent, id: string) {
    if (!this.busy && (!this.ignoreClick || event.detail === 0)) this.sceneSelected.emit(id);
  }
}
