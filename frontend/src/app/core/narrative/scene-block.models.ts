import type { Appearance } from '../../features/studio/models/story-builder.models';

export const BLOCK_TYPES = ['TITLE', 'TEXT', 'IMAGE', 'DIALOGUE', 'QUOTE', 'DIVIDER'] as const;
export type BlockType = (typeof BLOCK_TYPES)[number];

export interface BlockInput {
  type: BlockType;
  position: number;
  content: string | null;
  characterId: string | null;
  mediaAssetId: string | null;
  appearance: Appearance | null;
}

export interface SceneBlock extends BlockInput {
  id: string;
  sceneId: string;
}
