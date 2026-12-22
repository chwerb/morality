import { describe, expect, it } from 'vitest';
import { DurationPipe } from './duration.pipe';

describe('DurationPipe', () => {
  const pipe = new DurationPipe();
  it('distinguishes missing estimates from zero', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(0)).toBe('0 minutes');
  });
  it('formats singular, plural and compact labels', () => {
    expect(pipe.transform(1)).toBe('1 minute');
    expect(pipe.transform(20)).toBe('20 minutes');
    expect(pipe.transform(20, true)).toBe('20 min');
  });
});
