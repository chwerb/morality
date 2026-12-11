import type { GraphValidation, StoryGraphResponse } from '../models/story-builder.models';
import type { StudioExperience } from '../models/studio.models';

export function readiness(
  experience: StudioExperience,
  graph: StoryGraphResponse,
  validation: GraphValidation,
) {
  const hasIssue = (...codes: string[]) =>
    validation.issues.some(({ code }) => codes.includes(code));
  const startValid = !hasIssue('INVALID_START_SCENE');
  const scenesWithContent = new Set(
    graph.blocks
      .filter((block) =>
        block.type === 'IMAGE'
          ? !!block.mediaAssetId
          : block.type !== 'DIVIDER' && !!block.content?.trim(),
      )
      .map(({ sceneId }) => sceneId),
  );
  const emptyScenes = graph.scenes.filter(({ id }) => !scenesWithContent.has(id));
  const reachableEnding =
    startValid &&
    graph.scenes.some(
      ({ id, type }) =>
        type === 'ENDING' &&
        !validation.issues.some(
          (issue) => issue.code === 'UNREACHABLE_SCENE' && issue.sceneId === id,
        ),
    );

  return {
    emptyScenes,
    rows: [
      {
        title: 'Experience metadata',
        detail: 'Title, summary, theme and duration',
        section: 'edit',
        result:
          experience.title.trim() &&
          experience.summary.trim() &&
          experience.theme.trim() &&
          experience.estimatedMinutes
            ? 'Passed'
            : 'Recommended',
      },
      {
        title: 'Starting scene selected',
        detail: 'Story entry point',
        section: 'graph',
        result: startValid ? 'Passed' : 'Needs attention',
      },
      {
        title: 'Valid connections',
        detail: 'Choices, scene transitions and references',
        section: 'graph',
        result: validation.issues.some(
          ({ code }) => !['INVALID_START_SCENE', 'UNREACHABLE_SCENE'].includes(code),
        )
          ? 'Needs attention'
          : 'Passed',
      },
      {
        title: 'No unreachable scenes',
        detail: 'Paths from the starting scene',
        section: 'graph',
        result: !startValid
          ? 'Not checked'
          : hasIssue('UNREACHABLE_SCENE')
            ? 'Needs attention'
            : 'Passed',
      },
      {
        title: 'At least one reachable ending',
        detail: 'Recommended for a complete story',
        section: 'graph',
        result: !startValid ? 'Not checked' : reachableEnding ? 'Passed' : 'Recommended',
      },
      {
        title: 'All scenes contain content',
        detail: 'Recommended for the visitor experience',
        section: 'graph',
        result: !graph.scenes.length
          ? 'Not checked'
          : emptyScenes.length
            ? 'Recommended'
            : 'Passed',
      },
    ],
  };
}
