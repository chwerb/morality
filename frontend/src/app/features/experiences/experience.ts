export type ExperienceSort = 'featured' | 'shortest' | 'title';

export interface Experience {
  readonly id: string;
  readonly title: string;
  readonly summary: string | null;
  readonly theme: string | null;
  readonly estimatedMinutes: number | null;
  readonly versionId: string;
  readonly versionNumber: number;
  readonly publishedAt: string;
}

export interface ExperienceFilters {
  readonly query: string;
  readonly theme: string;
  readonly maxDuration: number;
  readonly sort: ExperienceSort;
}
