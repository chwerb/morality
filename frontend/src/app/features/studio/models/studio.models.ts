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
  sceneCount: number;
}

export interface CharacterInput {
  name: string;
  role: CharacterRole;
  description: string;
}

export interface StudioCharacter extends CharacterInput {
  id: string;
}

export interface ExperienceSummary extends ExperienceInput {
  id: string;
  status: ExperienceStatus;
  updatedAt: string;
  chapterCount: number;
  characterCount: number;
  sceneCount: number;
}

export interface StudioExperience extends ExperienceSummary {
  chapters: Chapter[];
  characters: StudioCharacter[];
}

/** Replace the mock through STUDIO_DATA when the coordinator approves the API. */
export interface StudioRepository {
  listExperiences(): Observable<ExperienceSummary[]>;
  getExperience(id: string): Observable<StudioExperience>;
  createExperience(input: ExperienceInput): Observable<StudioExperience>;
  updateExperience(id: string, input: ExperienceInput): Observable<StudioExperience>;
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
}
