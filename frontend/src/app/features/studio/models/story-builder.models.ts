import type { SceneBlock } from '../../../core/narrative/scene-block.models';

export const SCENE_TYPES = ['NARRATIVE', 'DECISION', 'REVEAL', 'REFLECTION', 'ENDING'] as const;
export type SceneType = (typeof SCENE_TYPES)[number];

export interface Point {
  positionX: number;
  positionY: number;
}

export interface Appearance {
  backgroundColor?: string | null;
  textColor?: string | null;
  alignment?: 'LEFT' | 'CENTER' | 'RIGHT' | null;
  fontSize?: number | null;
  spacing?: number | null;
}

export interface SceneRequest extends Point {
  chapterId: string;
  title: string;
  type: SceneType;
  nextSceneId: string | null;
  appearance: Appearance | null;
}

export interface Scene extends SceneRequest {
  experienceId: string;
  id: string;
}

export interface ChoiceRequest {
  label: string;
  position: number;
  destinationSceneId: string | null;
}

export interface Choice extends ChoiceRequest {
  id: string;
  sceneId: string;
}

export interface StoryGraph {
  startSceneId: string | null;
  scenes: Scene[];
  choices: Choice[];
}

export interface StoryGraphResponse extends StoryGraph {
  experienceId: string;
  blocks: SceneBlock[];
}

export interface ValidationIssue {
  code: string;
  sceneId: string | null;
  relatedId: string | null;
  message: string;
}

export interface GraphValidation {
  ready: boolean;
  issues: ValidationIssue[];
}
