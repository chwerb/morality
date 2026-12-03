export const EXPERIENCE_THEMES = [
  'Ethics',
  'Identity',
  'Justice',
  'Freedom',
  'Responsibility',
  'Sacrifice',
  'Truth',
] as const;

export type ExperienceTheme = (typeof EXPERIENCE_THEMES)[number];
export type ExperienceSort = 'featured' | 'shortest' | 'title';

export interface Experience {
  readonly id: string;
  readonly title: string;
  readonly subtitle: string;
  readonly description: string;
  readonly synopsis: readonly string[];
  readonly question: string;
  readonly themes: readonly ExperienceTheme[];
  readonly durationMinutes: number;
  readonly chapters: number;
  readonly image: string;
  readonly imageAlt: string;
  readonly contentNote: string;
  readonly featured: boolean;
}

export interface ExperienceFilters {
  readonly query?: string;
  readonly theme?: ExperienceTheme | '';
  readonly maxDuration?: number;
  readonly sort?: ExperienceSort;
}
