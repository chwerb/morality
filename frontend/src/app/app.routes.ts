import { Routes } from '@angular/router';

import { PublicLayout } from './layouts/public-layout/public-layout';
import { StudioLayout } from './layouts/studio-layout/studio-layout';
import { PlayerLayout } from './layouts/player-layout/player-layout';

import { Home } from './features/home/home';
import { STUDIO_ROUTES } from './features/studio/studio.routes';
import { Player } from './features/player/player';
import { authGuard, authChildGuard, participantGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in | MORALITY',
    loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
  },

  {
    path: 'register',
    title: 'Create account | MORALITY',
    loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
  },

  {
    path: 'studio',
    title: 'MORALITY Studio',
    component: StudioLayout,
    canActivate: [authGuard],
    canActivateChild: [authChildGuard],
    children: [
      ...STUDIO_ROUTES,
      {
        path: 'media',
        title: 'Media library | MORALITY Studio',
        loadComponent: () =>
          import('./features/studio/media-library/media-library.component').then(
            (m) => m.MediaLibraryComponent,
          ),
      },
    ],
  },

  {
    path: 'play',
    component: PlayerLayout,
    children: [
      {
        path: ':sessionId',
        component: Player,
        canActivate: [participantGuard],
      },
    ],
  },

  {
    path: '',
    component: PublicLayout,
    children: [
      {
        path: '',
        component: Home,
      },
      {
        path: 'journey',
        title: 'My journeys | MORALITY',
        canActivate: [participantGuard],
        loadComponent: () => import('./features/journey').then((m) => m.Journey),
      },
      {
        path: 'experiences',
        loadChildren: () =>
          import('./features/experiences/experiences.routes').then((m) => m.EXPERIENCE_ROUTES),
      },
    ],
  },

  {
    path: '**',
    redirectTo: '',
  },
];
