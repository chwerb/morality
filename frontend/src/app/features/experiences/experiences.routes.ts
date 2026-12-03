import { Routes } from '@angular/router';
import { ExperienceDetails } from './experience-details/experience-details';
import { ExperienceList } from './experience-list/experience-list';

// Mount beneath PublicLayout at `experiences`; see INTEGRATION.md for the shared-file handoff.
export const EXPERIENCE_ROUTES: Routes = [
  { path: '', component: ExperienceList, title: 'Experiences | MORALITY' },
  { path: ':experienceId', component: ExperienceDetails, title: 'Experience | MORALITY' },
];
