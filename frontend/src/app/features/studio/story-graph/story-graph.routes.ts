import { Routes } from '@angular/router';

/** Spread into the authenticated Studio child routes before the workspace fallback. */
export const STORY_GRAPH_ROUTES: Routes = [
  {
    path: 'experiences/:experienceId/graph',
    loadComponent: () => import('./story-graph-page').then((m) => m.StoryGraphPage),
  },
];
