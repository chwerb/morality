import { Observable } from 'rxjs';

export type ExperienceStatus = 'draft' | 'published';
export type CharacterRole = 'protagonist' | 'supporting' | 'antagonist';

export interface ExperienceInput {
  title: string;
  summary: string;
  description: string;
  theme: string;
  estimatedMinutes: number;
}

export interface ChapterInput {
  title: string;
  description: string;
}

export interface Chapter extends ChapterInput {
  id: string;
  position: number;
  sceneCount: number | null;
}

export interface CharacterInput {
  name: string;
  role: CharacterRole;
  description: string;
}

export interface StudioCharacter extends Omit<CharacterInput, 'role'> {
  id: string;
  role: CharacterRole | null;
}

export interface ExperienceSummary extends Omit<ExperienceInput, 'estimatedMinutes'> {
  id: string;
  status: ExperienceStatus;
  updatedAt: string;
  chapterCount: number;
  characterCount: number;
  sceneCount: number | null;
  estimatedMinutes: number | null;
}

export interface StudioExperience extends ExperienceSummary {
  chapters: Chapter[];
  characters: StudioCharacter[];
}

/** The UI consumes aggregates; the HTTP adapter composes the resource endpoints. */
export interface StudioRepository {
  listExperiences(): Observable<ExperienceSummary[]>;
  getExperience(id: string): Observable<StudioExperience>;
  createExperience(input: ExperienceInput): Observable<StudioExperience>;
  updateExperience(id: string, input: ExperienceInput): Observable<StudioExperience>;
  deleteExperience(id: string): Observable<void>;
  createChapter(experienceId: string, input: ChapterInput): Observable<StudioExperience>;
  updateChapter(
    experienceId: string,
    chapterId: string,
    input: ChapterInput,
  ): Observable<StudioExperience>;
  deleteChapter(experienceId: string, chapterId: string): Observable<StudioExperience>;
  reorderChapters(experienceId: string, chapterIds: string[]): Observable<StudioExperience>;
  createCharacter(experienceId: string, input: CharacterInput): Observable<StudioExperience>;
  updateCharacter(
    experienceId: string,
    characterId: string,
    input: CharacterInput,
  ): Observable<StudioExperience>;
  deleteCharacter(experienceId: string, characterId: string): Observable<StudioExperience>;
}
