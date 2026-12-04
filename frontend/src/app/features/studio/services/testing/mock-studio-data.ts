import { inject, Injectable, InjectionToken } from '@angular/core';
import { map, Observable, timer } from 'rxjs';
import {
  ChapterInput,
  CharacterInput,
  ExperienceInput,
  ExperienceSummary,
  StudioExperience,
  StudioRepository,
} from '../../models/studio.models';
import { StudioDataError } from '../studio-data';

export const STUDIO_MOCK_DELAY = new InjectionToken('Studio mock delay', {
  providedIn: 'root',
  factory: () => 180,
});

/** Deterministic fixtures for explicit test providers; never registered in the application. */
@Injectable({ providedIn: 'root' })
export class MockStudioDataService implements StudioRepository {
  private readonly delay = inject(STUDIO_MOCK_DELAY);
  private sequence = 0;
  private readonly experiences = new Map<string, StudioExperience>(
    seedExperiences().map((e) => [e.id, e]),
  );

  listExperiences(): Observable<ExperienceSummary[]> {
    return this.respond(() =>
      [...this.experiences.values()]
        .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
        .map(({ chapters, characters, ...summary }) => summary),
    );
  }

  getExperience(id: string) {
    return this.respond(() => this.find(id));
  }

  createExperience(input: ExperienceInput) {
    return this.respond(() => {
      const experience: StudioExperience = {
        ...this.experienceInput(input),
        id: this.id('experience'),
        status: 'draft',
        updatedAt: new Date().toISOString(),
        chapters: [],
        characters: [],
        chapterCount: 0,
        characterCount: 0,
        sceneCount: 0,
      };
      this.experiences.set(experience.id, experience);
      return experience;
    });
  }

  updateExperience(id: string, input: ExperienceInput) {
    return this.respond(() => this.save({ ...this.find(id), ...this.experienceInput(input) }));
  }

  deleteExperience(id: string): Observable<void> {
    return this.respond(() => {
      const experience = this.find(id);
      if (experience.chapters.length || experience.characters.length)
        throw new StudioDataError(
          'Remove the chapters and characters before deleting this experience.',
          409,
        );
      this.experiences.delete(id);
    });
  }

  createChapter(experienceId: string, input: ChapterInput) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      const chapter = {
        ...this.chapterInput(input),
        id: this.id('chapter'),
        position: experience.chapters.length + 1,
        sceneCount: 0,
      };
      return this.save({ ...experience, chapters: [...experience.chapters, chapter] });
    });
  }

  updateChapter(experienceId: string, chapterId: string, input: ChapterInput) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      this.requireChild(experience.chapters, chapterId, 'Chapter');
      const values = this.chapterInput(input);
      return this.save({
        ...experience,
        chapters: experience.chapters.map((c) => (c.id === chapterId ? { ...c, ...values } : c)),
      });
    });
  }

  deleteChapter(experienceId: string, chapterId: string) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      const chapter = this.requireChild(experience.chapters, chapterId, 'Chapter');
      if (chapter.sceneCount !== null && chapter.sceneCount > 0)
        throw new StudioDataError('This chapter contains scenes and cannot be removed.', 409);
      const chapters = experience.chapters
        .filter((c) => c.id !== chapterId)
        .map((c, index) => ({ ...c, position: index + 1 }));
      return this.save({ ...experience, chapters });
    });
  }

  reorderChapters(experienceId: string, chapterIds: string[]) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      if (
        chapterIds.length !== experience.chapters.length ||
        new Set(chapterIds).size !== chapterIds.length ||
        chapterIds.some((id) => !experience.chapters.some((c) => c.id === id))
      ) {
        throw new StudioDataError('The chapter order has changed. Reload and try again.', 409);
      }
      return this.save({
        ...experience,
        chapters: chapterIds.map((id, index) => ({
          ...this.requireChild(experience.chapters, id, 'Chapter'),
          position: index + 1,
        })),
      });
    });
  }

  createCharacter(experienceId: string, input: CharacterInput) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      const character = { ...this.characterInput(input), id: this.id('character') };
      return this.save({ ...experience, characters: [...experience.characters, character] });
    });
  }

  updateCharacter(experienceId: string, characterId: string, input: CharacterInput) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      this.requireChild(experience.characters, characterId, 'Character');
      const values = this.characterInput(input);
      return this.save({
        ...experience,
        characters: experience.characters.map((c) =>
          c.id === characterId ? { ...c, ...values } : c,
        ),
      });
    });
  }

  deleteCharacter(experienceId: string, characterId: string) {
    return this.respond(() => {
      const experience = this.find(experienceId);
      this.requireChild(experience.characters, characterId, 'Character');
      return this.save({
        ...experience,
        characters: experience.characters.filter((character) => character.id !== characterId),
      });
    });
  }

  private respond<T>(operation: () => T): Observable<T> {
    // Deferred execution models latency, cancellation and observable API failures.
    return timer(this.delay).pipe(map(() => structuredClone(operation())));
  }

  private find(id: string): StudioExperience {
    const experience = this.experiences.get(id);
    if (!experience) throw new StudioDataError('This experience could not be found.', 404);
    return experience;
  }

  private requireChild<T extends { id: string }>(items: T[], id: string, label: string): T {
    const item = items.find((candidate) => candidate.id === id);
    if (!item) throw new StudioDataError(`${label} could not be found in this experience.`, 404);
    return item;
  }

  private save(experience: StudioExperience): StudioExperience {
    const saved = {
      ...experience,
      updatedAt: new Date().toISOString(),
      chapterCount: experience.chapters.length,
      characterCount: experience.characters.length,
      sceneCount: experience.chapters.some((chapter) => chapter.sceneCount === null)
        ? null
        : experience.chapters.reduce((sum, chapter) => sum + chapter.sceneCount!, 0),
    };
    this.experiences.set(saved.id, saved);
    return saved;
  }

  private id(prefix: string) {
    return `${prefix}-${++this.sequence}`;
  }

  private text(value: string, label: string, min: number, max: number): string {
    const trimmed = value.trim();
    if (trimmed.length < min || trimmed.length > max)
      throw new StudioDataError(`${label} must be between ${min} and ${max} characters.`, 400);
    return trimmed;
  }

  private experienceInput(input: ExperienceInput): ExperienceInput {
    if (
      !Number.isInteger(input.estimatedMinutes) ||
      input.estimatedMinutes < 1 ||
      input.estimatedMinutes > 240
    ) {
      throw new StudioDataError('Duration must be a whole number from 1 to 240 minutes.', 400);
    }
    return {
      title: this.text(input.title, 'Title', 3, 120),
      summary: this.text(input.summary, 'Summary', 10, 280),
      description: this.text(input.description, 'Description', 0, 5000),
      theme: this.text(input.theme, 'Theme', 3, 80),
      estimatedMinutes: input.estimatedMinutes,
    };
  }

  private chapterInput(input: ChapterInput): ChapterInput {
    return {
      title: this.text(input.title, 'Title', 3, 120),
      description: this.text(input.description, 'Description', 0, 1000),
    };
  }

  private characterInput(input: CharacterInput): CharacterInput {
    if (!['protagonist', 'supporting', 'antagonist'].includes(input.role))
      throw new StudioDataError('Choose a valid character role.', 400);
    return {
      name: this.text(input.name, 'Name', 2, 80),
      role: input.role,
      description: this.text(input.description, 'Description', 10, 2000),
    };
  }
}

function seedExperiences(): StudioExperience[] {
  return [
    {
      id: 'last-signal',
      title: 'The Last Signal',
      theme: 'Responsibility & sacrifice',
      status: 'draft',
      summary: 'One transmission. Two lives. A decision that will outlast the silence.',
      description:
        'At a remote listening station, a distress call forces a scientist to choose between a promise and an unknown life.',
      estimatedMinutes: 20,
      updatedAt: '2026-12-02T14:30:00Z',
      chapterCount: 2,
      characterCount: 2,
      sceneCount: 4,
      chapters: [
        {
          id: 'signal-arrival',
          title: 'The arrival',
          description: 'A quiet station receives an unexpected signal.',
          position: 1,
          sceneCount: 4,
        },
        {
          id: 'signal-response',
          title: 'The response',
          description: 'What do we owe a voice we have never met?',
          position: 2,
          sceneCount: 0,
        },
      ],
      characters: [
        {
          id: 'signal-mara',
          name: 'Mara Voss',
          role: 'protagonist',
          description:
            'A scientist whose commitment to her work is tested by a promise to her family.',
        },
        {
          id: 'signal-elias',
          name: 'Elias',
          role: 'supporting',
          description: 'An unfamiliar voice on the radio, asking for help before the signal fades.',
        },
      ],
    },
    {
      id: 'quiet-verdict',
      title: 'A Quiet Verdict',
      theme: 'Justice & loyalty',
      status: 'published',
      summary: 'In a small town, telling the truth comes at a personal cost.',
      description:
        'A witness must decide how far loyalty can stretch before it becomes complicity.',
      estimatedMinutes: 15,
      updatedAt: '2026-12-01T09:00:00Z',
      chapterCount: 0,
      characterCount: 0,
      sceneCount: 0,
      chapters: [],
      characters: [],
    },
    {
      id: 'price-of-silence',
      title: 'The Price of Silence',
      theme: 'Truth & belonging',
      status: 'draft',
      summary: 'A secret shared between friends changes the meaning of belonging.',
      description: '',
      estimatedMinutes: 25,
      updatedAt: '2026-11-30T11:00:00Z',
      chapterCount: 0,
      characterCount: 0,
      sceneCount: 0,
      chapters: [],
      characters: [],
    },
  ];
}
