import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, of, throwError } from 'rxjs';
import { API_BASE_URL } from '../../core/auth/auth.config';
import { Experience, ExperienceFilters } from './experience';

@Injectable({ providedIn: 'root' })
export class ExperienceService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL).replace(/\/$/, '')}/public/experiences`;

  list() {
    return this.http.get<readonly Experience[]>(this.url);
  }

  getById(id: string) {
    // Legacy fixture links are not UUIDs and cannot identify a published experience.
    if (!/^[\da-f]{8}(?:-[\da-f]{4}){3}-[\da-f]{12}$/i.test(id)) return of(null);

    return this.http.get<Experience>(`${this.url}/${encodeURIComponent(id)}`).pipe(
      catchError((error: unknown) => {
        if (error instanceof HttpErrorResponse && [404, 410].includes(error.status)) {
          return of(null);
        }
        return throwError(() => error);
      }),
    );
  }

  filter(
    experiences: readonly Experience[],
    { query, theme, maxDuration, sort }: ExperienceFilters,
  ): Experience[] {
    const search = query.trim().toLocaleLowerCase();
    const results = experiences.filter((item) => {
      const text = [item.title, item.summary, item.theme].join(' ').toLocaleLowerCase();
      return (
        (!search || text.includes(search)) &&
        (!theme || item.theme === theme) &&
        (!maxDuration || (item.estimatedMinutes !== null && item.estimatedMinutes <= maxDuration))
      );
    });

    if (sort === 'shortest') {
      return results.sort(
        (a, b) => (a.estimatedMinutes ?? Infinity) - (b.estimatedMinutes ?? Infinity),
      );
    }
    if (sort === 'title') return results.sort((a, b) => a.title.localeCompare(b.title));
    return results;
  }
}
