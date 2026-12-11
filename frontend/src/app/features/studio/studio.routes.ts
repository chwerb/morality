import { Routes } from '@angular/router';
import { STORY_GRAPH_ROUTES } from './story-graph/story-graph.routes';

/** Mount as StudioLayout children; the coordinator owns app.routes.ts and auth guards. */
export const STUDIO_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'experiences',
    pathMatch: 'full',
    loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'experiences/new',
    loadComponent: () => import('./workspace/experience-editor').then((m) => m.ExperienceEditor),
  },
  {
    path: 'experiences/:experienceId/edit',
    loadComponent: () => import('./workspace/experience-editor').then((m) => m.ExperienceEditor),
  },
  {
    path: 'experiences/:experienceId/chapters',
    loadComponent: () => import('./chapters/chapter-manager').then((m) => m.ChapterManager),
  },
  {
    path: 'experiences/:experienceId/characters',
    loadComponent: () => import('./characters/character-manager').then((m) => m.CharacterManager),
  },
  ...STORY_GRAPH_ROUTES,
  {
    path: 'experiences/:experienceId/publishing',
    loadComponent: () => import('./publication/publication-page').then((m) => m.PublicationPage),
  },
  {
    path: 'experiences/:experienceId/scenes/:sceneId',
    loadComponent: () =>
      import('./scene-designer/scene-designer.component').then((m) => m.SceneDesignerComponent),
  },
  {
    path: 'experiences/:experienceId',
    loadComponent: () =>
      import('./workspace/experience-workspace').then((m) => m.ExperienceWorkspace),
  },
];
