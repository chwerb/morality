import { Point, StoryGraph } from '../models/story-builder.models';

export const NODE_WIDTH = 192;
export const NODE_HEIGHT = 70;
export const POSITION_LIMIT = 100_000;

export function boundedPosition(value: number) {
  return Math.max(-POSITION_LIMIT, Math.min(POSITION_LIMIT, Math.round(value)));
}

export function connections(graph: StoryGraph) {
  return [
    ...graph.scenes.flatMap((scene) =>
      scene.nextSceneId
        ? [{ id: scene.id, sourceId: scene.id, targetId: scene.nextSceneId, choice: false }]
        : [],
    ),
    ...graph.choices.flatMap((choice) =>
      choice.destinationSceneId
        ? [
            {
              id: choice.id,
              sourceId: choice.sceneId,
              targetId: choice.destinationSceneId,
              choice: true,
            },
          ]
        : [],
    ),
  ];
}

export function edgePath(from: Point, to: Point, lane = 0, self = false) {
  const x = from.positionX + NODE_WIDTH / 2 + lane;
  const y = from.positionY + NODE_HEIGHT;
  const endX = to.positionX + NODE_WIDTH / 2 + lane;
  const endY = to.positionY - 3;
  if (self || endY < y + 24) {
    const side = Math.max(from.positionX, to.positionX) + NODE_WIDTH + 26 + lane;
    return `M ${x} ${y} v 14 H ${side} V ${endY - 16} H ${endX} V ${endY}`;
  }
  const midY = (y + endY) / 2 + lane / 2;
  return `M ${x} ${y} V ${midY} H ${endX} V ${endY}`;
}
