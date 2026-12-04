import { TestBed } from '@angular/core/testing';
import { ExperienceService } from './experience.service';

describe('ExperienceService', () => {
  let service: ExperienceService;

  beforeEach(() => {
    service = TestBed.inject(ExperienceService);
  });

  it('searches titles, descriptions and themes without case or surrounding whitespace affecting results', () => {
    expect(service.filter({ query: '  ROOTS OF EVIL  ' }).map((item) => item.id)).toEqual([
      'the-roots-of-evil',
    ]);
    expect(service.filter({ query: 'remote coast' }).map((item) => item.id)).toEqual([
      'the-last-light',
    ]);
    expect(service.filter({ query: 'identity' }).map((item) => item.id)).toEqual([
      'the-other-self',
    ]);
  });

  it('combines search, theme and inclusive duration filters', () => {
    expect(
      service
        .filter({ query: 'light', theme: 'Sacrifice', maxDuration: 20 })
        .map((item) => item.id),
    ).toEqual(['the-last-light']);
    expect(service.filter({ query: 'light', theme: 'Justice', maxDuration: 20 })).toEqual([]);
    expect(service.filter({ theme: 'Ethics', maxDuration: 30 }).map((item) => item.id)).toEqual([
      'the-last-light',
    ]);
  });

  it('handles empty and unmatched searches', () => {
    expect(service.filter({ query: '   ' })).toHaveLength(service.experiences().length);
    expect(service.filter({ query: 'no-such-story' })).toEqual([]);
  });

  it('sorts results without changing the source catalogue', () => {
    const originalIds = service.experiences().map((item) => item.id);
    const durations = service.filter({ sort: 'shortest' }).map((item) => item.durationMinutes);
    expect(durations).toEqual([20, 25, 30, 35, 45, 50]);
    expect(service.filter({ sort: 'title' })[0].title).toBe('A Perfect Order');
    expect(service.experiences().map((item) => item.id)).toEqual(originalIds);
  });

  it('returns featured experiences and safely handles an unknown identifier', () => {
    expect(service.featuredExperiences()).toHaveLength(3);
    expect(service.featuredExperiences().every((item) => item.featured)).toBe(true);
    expect(service.getById('the-roots-of-evil')?.title).toBe('The Roots of Evil');
    expect(service.getById('missing')).toBeUndefined();
  });
});
