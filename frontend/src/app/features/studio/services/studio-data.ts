import { inject, InjectionToken } from '@angular/core';
import { StudioRepository } from '../models/studio.models';
import { HttpStudioDataService } from './http-studio-data';

export { StudioDataError, studioErrorMessage } from './studio-error';

/** Production always uses REST. Tests must explicitly provide their fixture repository. */
export const STUDIO_DATA = new InjectionToken<StudioRepository>('Studio data', {
  providedIn: 'root',
  factory: () => inject(HttpStudioDataService),
});
