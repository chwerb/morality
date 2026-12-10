import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output } from '@angular/core';
import type { Appearance } from '../../features/studio/models/story-builder.models';
import type { BlockType } from '../../core/narrative/scene-block.models';

/** Ordered presentation data, resolved by the caller; no authoring or HTTP dependency. */
export interface RenderedSceneBlock {
  id: string;
  type: BlockType;
  content: string | null;
  appearance?: Appearance | null;
  speaker?: string;
  imageUrl?: string;
}

export const HEX_COLOR = /^#[0-9a-f]{6}$/i;

@Component({
  selector: 'app-scene-renderer',
  templateUrl: './scene-renderer.component.html',
  styleUrl: './scene-renderer.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SceneRendererComponent {
  @Input({ required: true }) blocks: readonly RenderedSceneBlock[] = [];
  @Input() appearance?: Appearance | null;
  @Input() chapterTitle?: string;
  @Output() imageUnavailable = new EventEmitter<string>();

  protected color(value?: string | null) {
    return value && HEX_COLOR.test(value) ? value : null;
  }

  protected alignment(value?: Appearance['alignment']) {
    switch (value) {
      case 'LEFT':
        return 'left';
      case 'CENTER':
        return 'center';
      case 'RIGHT':
        return 'right';
      default:
        return null;
    }
  }

  protected pixels(value: number | null | undefined, min: number, max: number) {
    return typeof value === 'number' && Number.isInteger(value) && value >= min && value <= max
      ? value
      : null;
  }

  protected imageSource(url?: string) {
    // Only resolved object URLs, HTTP(S), and same-origin absolute paths are supported.
    return url && /^(?:blob:https?:\/\/|https?:\/\/|\/(?![/\\]))/i.test(url) ? url : null;
  }
}
