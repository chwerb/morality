import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, forkJoin, map, Observable, switchMap, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/auth/auth.config';
import {
  Chapter,
  ChapterInput,
  CharacterInput,
  CharacterRole,
  ExperienceInput,
  ExperienceSummary,
  StudioCharacter,
  StudioExperience,
  StudioRepository,
} from '../models/studio.models';
import { normalizeStudioError, StudioDataError } from './studio-error';

interface ExperienceDto {
  id: string;
  title: string;
  description: string | null;
  summary: string | null;
  theme: string | null;
  estimatedMinutes: number | null;
  status: 'DRAFT' | 'PUBLISHED';
  updatedAt: string;
  chapterCount: number;
  characterCount: number;
  sceneCount: number | null;
}
interface ChapterDto {
  id: string;
  title: string;
  description: string | null;
  position: number;
  sceneCount: number | null;
}
interface CharacterDto {
  id: string;
  name: string;
  description: string | null;
  role: 'PROTAGONIST' | 'SUPPORTING' | 'ANTAGONIST' | null;
}

@Injectable({ providedIn: 'root' })
export class HttpStudioDataService implements StudioRepository {
  private readonly http = inject(HttpClient);
  private readonly base = `${inject(API_BASE_URL).replace(/\/$/, '')}/experiences`;

  listExperiences(): Observable<ExperienceSummary[]> {
    return this.checked(
      this.http
        .get<ExperienceDto[]>(this.base)
        .pipe(map((items) => items.map((item) => this.summary(item)))),
    );
  }

  getExperience(id: string): Observable<StudioExperience> {
    const url = this.url(id);
    return this.checked(
      forkJoin({
        experience: this.http.get<ExperienceDto>(url),
        chapters: this.http.get<ChapterDto[]>(`${url}/chapters`),
        characters: this.http.get<CharacterDto[]>(`${url}/characters`),
      }).pipe(
        map(({ experience, chapters, characters }) => ({
          ...this.summary(experience),
          chapters: chapters
            .map((chapter) => this.chapter(chapter))
            .sort((a, b) => a.position - b.position),
          characters: characters.map((character) => this.character(character)),
        })),
      ),
    );
  }

  createExperience(input: ExperienceInput): Observable<StudioExperience> {
    // The newly-created experience has no children. No second request can turn a
    // successful POST into an apparent failure and accidentally duplicate it.
    return this.checked(
      this.http.post<ExperienceDto>(this.base, this.metadata(input)).pipe(
        map((experience) => {
          try {
            return { ...this.summary(experience), chapters: [], characters: [] };
          } catch {
            // A successful HTTP status acknowledges creation even if the body is
            // from an incompatible server. Never offer another POST as a retry.
            throw new StudioDataError(
              'The server created the experience but returned an incompatible response. Return to your experiences to check the saved record; do not create it again. The Studio API alignment must be deployed before editing.',
              0,
              true,
            );
          }
        }),
      ),
    );
  }

  updateExperience(id: string, input: ExperienceInput): Observable<StudioExperience> {
    return this.writeAndReload(
      id,
      this.http.put<ExperienceDto>(this.url(id), this.metadata(input)),
    );
  }

  deleteExperience(id: string): Observable<void> {
    return this.checked(this.http.delete<void>(this.url(id)));
  }

  createChapter(experienceId: string, input: ChapterInput): Observable<StudioExperience> {
    const url = `${this.url(experienceId)}/chapters`;
    // Gaps are legal. Never use length+1, which could reuse an occupied position.
    return this.checked(
      this.http.get<ChapterDto[]>(url).pipe(
        switchMap((chapters) =>
          this.writeAndReload(
            experienceId,
            this.http.post<ChapterDto>(url, {
              ...input,
              position: Math.max(0, ...chapters.map((chapter) => chapter.position)) + 1,
            }),
          ),
        ),
      ),
    );
  }

  updateChapter(
    experienceId: string,
    chapterId: string,
    input: ChapterInput,
  ): Observable<StudioExperience> {
    const url = `${this.url(experienceId)}/chapters/${encodeURIComponent(chapterId)}`;
    return this.checked(
      this.http.get<ChapterDto>(url).pipe(
        switchMap((chapter) =>
          this.writeAndReload(
            experienceId,
            this.http.put<ChapterDto>(url, {
              ...input,
              position: chapter.position,
            }),
          ),
        ),
      ),
    );
  }

  deleteChapter(experienceId: string, chapterId: string): Observable<StudioExperience> {
    return this.writeAndReload(
      experienceId,
      this.http.delete<void>(`${this.url(experienceId)}/chapters/${encodeURIComponent(chapterId)}`),
    );
  }

  reorderChapters(experienceId: string, chapterIds: string[]): Observable<StudioExperience> {
    // One transaction on the backend, never a series of individual position PUTs.
    return this.writeAndReload(
      experienceId,
      this.http.put<ChapterDto[]>(`${this.url(experienceId)}/chapters/reorder`, { chapterIds }),
    );
  }

  createCharacter(experienceId: string, input: CharacterInput): Observable<StudioExperience> {
    return this.writeAndReload(
      experienceId,
      this.http.post<CharacterDto>(
        `${this.url(experienceId)}/characters`,
        this.characterInput(input),
      ),
    );
  }

  updateCharacter(
    experienceId: string,
    characterId: string,
    input: CharacterInput,
  ): Observable<StudioExperience> {
    return this.writeAndReload(
      experienceId,
      this.http.put<CharacterDto>(
        `${this.url(experienceId)}/characters/${encodeURIComponent(characterId)}`,
        this.characterInput(input),
      ),
    );
  }

  deleteCharacter(experienceId: string, characterId: string): Observable<StudioExperience> {
    return this.writeAndReload(
      experienceId,
      this.http.delete<void>(
        `${this.url(experienceId)}/characters/${encodeURIComponent(characterId)}`,
      ),
    );
  }

  private url(id: string) {
    return `${this.base}/${encodeURIComponent(id)}`;
  }

  private metadata(input: ExperienceInput): ExperienceInput {
    // Explicit allowlist: forms never send ownership, lifecycle or derived totals.
    return {
      title: input.title,
      summary: input.summary,
      description: input.description,
      theme: input.theme,
      estimatedMinutes: input.estimatedMinutes,
    };
  }

  private characterInput(input: CharacterInput) {
    return { name: input.name, description: input.description, role: input.role.toUpperCase() };
  }

  private summary(dto: ExperienceDto): ExperienceSummary {
    if (
      !['DRAFT', 'PUBLISHED'].includes(dto.status) ||
      !Number.isInteger(dto.chapterCount) ||
      !Number.isInteger(dto.characterCount)
    ) {
      throw new StudioDataError(
        'This server does not support the Studio API contract. Please contact the project coordinator.',
        0,
      );
    }
    return {
      id: dto.id,
      title: dto.title,
      description: dto.description ?? '',
      summary: dto.summary ?? '',
      theme: dto.theme ?? '',
      estimatedMinutes: dto.estimatedMinutes ?? null,
      status: dto.status === 'PUBLISHED' ? 'published' : 'draft',
      updatedAt: dto.updatedAt,
      chapterCount: dto.chapterCount,
      characterCount: dto.characterCount,
      sceneCount: dto.sceneCount ?? null,
    };
  }

  private chapter(dto: ChapterDto): Chapter {
    return {
      id: dto.id,
      title: dto.title,
      description: dto.description ?? '',
      position: dto.position,
      sceneCount: dto.sceneCount ?? null,
    };
  }

  private character(dto: CharacterDto): StudioCharacter {
    if (dto.role != null && !['PROTAGONIST', 'SUPPORTING', 'ANTAGONIST'].includes(dto.role)) {
      throw new StudioDataError('This server returned an unsupported character role.', 0);
    }
    return {
      id: dto.id,
      name: dto.name,
      description: dto.description ?? '',
      role: (dto.role?.toLowerCase() as CharacterRole) ?? null,
    };
  }

  private writeAndReload(id: string, write: Observable<unknown>): Observable<StudioExperience> {
    return this.checked(
      write.pipe(
        switchMap(() =>
          this.getExperience(id).pipe(
            catchError((error) =>
              throwError(
                () =>
                  new StudioDataError(
                    'Your change was saved, but the updated experience could not be loaded. Reload to continue; do not submit the change again.',
                    normalizeStudioError(error).status,
                    true,
                  ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  private checked<T>(request: Observable<T>): Observable<T> {
    return request.pipe(catchError((error) => throwError(() => normalizeStudioError(error))));
  }
}
