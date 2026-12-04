import { Routes } from '@angular/router';

import { PublicLayout } from './layouts/public-layout/public-layout';
import { StudioLayout } from './layouts/studio-layout/studio-layout';
import { PlayerLayout } from './layouts/player-layout/player-layout';

import { Home } from './features/home/home';
import { STUDIO_ROUTES } from './features/studio/studio.routes';
import { Player } from './features/player/player';

export const routes: Routes = [

  {
    path: 'studio',
    component: StudioLayout,
    children: [
      ...STUDIO_ROUTES,
      {
        path: 'media',
        loadComponent: () => import('./features/studio/dashboard/dashboard').then(m => m.Dashboard)
      }
    ]
  },

  {
    path: 'play',
    component: PlayerLayout,
    children: [
      {
        path: ':sessionId',
        component: Player
      }
    ]
  },

  {
    path: '',
    component: PublicLayout,
    children: [
      {
        path: '',
        component: Home
      },
      {
        path: 'experiences',
        loadChildren: () => import('./features/experiences/experiences.routes')
          .then(m => m.EXPERIENCE_ROUTES)
      }
    ]
  },

  {
    path: '**',
    redirectTo: ''
  }

];
