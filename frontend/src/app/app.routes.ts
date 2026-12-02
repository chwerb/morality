import { Routes } from '@angular/router';

import { PublicLayout } from './layouts/public-layout/public-layout';
import { StudioLayout } from './layouts/studio-layout/studio-layout';
import { PlayerLayout } from './layouts/player-layout/player-layout';

import { Home } from './features/home/home';
import { ExperienceList } from './features/experiences/experience-list/experience-list';
import { Dashboard } from './features/studio/dashboard/dashboard';
import { Player } from './features/player/player';

export const routes: Routes = [

  {
    path: 'studio',
    component: StudioLayout,
    children: [
      {
        path: '',
        component: Dashboard
      },
      {
        path: 'experiences',
        component: Dashboard
      },
      {
        path: 'media',
        component: Dashboard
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
        component: ExperienceList
      }
    ]
  },

  {
    path: '**',
    redirectTo: ''
  }

];
