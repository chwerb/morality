import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ExperienceInput } from '../../models/studio.models';
import { MockStudioDataService, STUDIO_MOCK_DELAY } from './mock-studio-data';

describe('MockStudioDataService', () => {
  let service: MockStudioDataService;
  const input: ExperienceInput = {
    title: '  The promise  ',
    summary: 'A promise is tested when two strangers meet.',
    description: '',
    theme: 'Duty & care',
    estimatedMinutes: 20,
  };
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [{ provide: STUDIO_MOCK_DELAY, useValue: 0 }] });
    service = TestBed.inject(MockStudioDataService);
  });

  it('creates a trimmed draft, updates metadata and refreshes dashboard summaries', async () => {
    const created = await firstValueFrom(service.createExperience(input));
    expect(created).toMatchObject({
      title: 'The promise',
      status: 'draft',
      chapterCount: 0,
      characters: [],
    });
    await firstValueFrom(
      service.updateExperience(created.id, { ...input, title: 'A different promise' }),
    );
    expect(
      (await firstValueFrom(service.listExperiences())).find((e) => e.id === created.id)?.title,
    ).toBe('A different promise');
  });

  it('rejects blank names and fractional durations without creating a record', async () => {
    await expect(
      firstValueFrom(service.createExperience({ ...input, title: '   ' })),
    ).rejects.toMatchObject({ status: 400 });
    await expect(
      firstValueFrom(service.createExperience({ ...input, estimatedMinutes: 1.5 })),
    ).rejects.toMatchObject({ status: 400 });
    expect(await firstValueFrom(service.listExperiences())).toHaveLength(3);
  });

  it('returns missing-resource errors and scopes child updates to the experience', async () => {
    await expect(firstValueFrom(service.getExperience('missing'))).rejects.toMatchObject({
      status: 404,
    });
    await expect(
      firstValueFrom(
        service.updateChapter('quiet-verdict', 'signal-arrival', {
          title: 'Wrong parent',
          description: '',
        }),
      ),
    ).rejects.toMatchObject({ status: 404 });
    await expect(
      firstValueFrom(
        service.updateCharacter('quiet-verdict', 'signal-mara', {
          name: 'Wrong parent',
          role: 'supporting',
          description: 'A valid description.',
        }),
      ),
    ).rejects.toMatchObject({ status: 404 });
  });

  it('adds and edits a chapter, reorders atomically and removes an empty chapter', async () => {
    let experience = await firstValueFrom(
      service.createChapter('last-signal', {
        title: 'After the call',
        description: 'A new beginning.',
      }),
    );
    const chapter = experience.chapters[2];
    experience = await firstValueFrom(
      service.updateChapter(experience.id, chapter.id, {
        title: 'An open ending',
        description: '',
      }),
    );
    expect(experience.chapters[2].title).toBe('An open ending');
    const ids = experience.chapters.map((c) => c.id).reverse();
    experience = await firstValueFrom(service.reorderChapters(experience.id, ids));
    expect(experience.chapters.map((c) => c.id)).toEqual(ids);
    expect(experience.chapters.map((c) => c.position)).toEqual([1, 2, 3]);
    experience = await firstValueFrom(service.deleteChapter(experience.id, chapter.id));
    expect(experience.chapterCount).toBe(2);
    expect(experience.chapters.map((c) => c.position)).toEqual([1, 2]);
    expect(experience.sceneCount).toBe(4);
  });

  it('rejects partial, duplicate and foreign reorder lists without changing order', async () => {
    for (const ids of [
      ['signal-arrival'],
      ['signal-arrival', 'signal-arrival'],
      ['signal-arrival', 'foreign'],
    ]) {
      await expect(
        firstValueFrom(service.reorderChapters('last-signal', ids)),
      ).rejects.toMatchObject({ status: 409 });
    }
    expect(
      (await firstValueFrom(service.getExperience('last-signal'))).chapters.map((c) => c.id),
    ).toEqual(['signal-arrival', 'signal-response']);
  });

  it('preserves chapters containing scenes', async () => {
    await expect(
      firstValueFrom(service.deleteChapter('last-signal', 'signal-arrival')),
    ).rejects.toMatchObject({ status: 409 });
    expect((await firstValueFrom(service.getExperience('last-signal'))).sceneCount).toBe(4);
  });

  it('creates and edits characters without changing their IDs', async () => {
    let experience = await firstValueFrom(
      service.createCharacter('last-signal', {
        name: '  Noor  ',
        role: 'supporting',
        description: 'A traveller with a difficult promise.',
      }),
    );
    const character = experience.characters[2];
    experience = await firstValueFrom(
      service.updateCharacter(experience.id, character.id, { ...character, role: 'protagonist' }),
    );
    expect(experience.characters[2]).toMatchObject({
      id: character.id,
      name: 'Noor',
      role: 'protagonist',
    });
    expect(experience.characterCount).toBe(3);
  });

  it('returns isolated copies so callers cannot mutate stored narrative data', async () => {
    const experience = await firstValueFrom(service.getExperience('last-signal'));
    experience.chapters.splice(0);
    expect((await firstValueFrom(service.getExperience('last-signal'))).chapters).toHaveLength(2);
  });

  it('deletes only empty experiences and scopes character deletion to its parent', async () => {
    await expect(firstValueFrom(service.deleteExperience('last-signal'))).rejects.toMatchObject({
      status: 409,
    });
    await expect(
      firstValueFrom(service.deleteCharacter('quiet-verdict', 'signal-mara')),
    ).rejects.toMatchObject({ status: 404 });
    const updated = await firstValueFrom(service.deleteCharacter('last-signal', 'signal-mara'));
    expect(updated.characterCount).toBe(1);
    expect(updated.characters.map((character) => character.id)).not.toContain('signal-mara');
    await firstValueFrom(service.deleteExperience('quiet-verdict'));
    await expect(firstValueFrom(service.getExperience('quiet-verdict'))).rejects.toMatchObject({
      status: 404,
    });
  });
});
