import { accountReturnUrl, participantReturnUrl, safeStudioReturnUrl } from './auth-navigation';

describe('participant return navigation', () => {
  it.each(['/journey', '/play/session-1', '/experiences/story-1'])(
    'keeps the intended destination %s for both roles',
    (url) => {
      expect(accountReturnUrl(url, 'READER')).toBe(url);
      expect(accountReturnUrl(url, 'WRITER')).toBe(url);
    },
  );

  it.each([
    '//external.example',
    '/play/../studio',
    '/play/%2e%2e',
    '/journey/(other:studio)',
    '/experiences/story;next=studio',
    '/studio',
  ])('rejects %s for readers', (url) => {
    expect(participantReturnUrl(url)).toBeNull();
    expect(accountReturnUrl(url, 'READER')).toBe('/experiences');
  });
});

describe('safeStudioReturnUrl', () => {
  it.each([
    '/studio',
    '/studio/experiences/new',
    '/studio/experiences/story-42/edit?tab=summary#name',
    '/studio?search=an%20experience',
  ])('preserves the intended Studio destination %s', (url) => {
    expect(safeStudioReturnUrl(url)).toBe(url);
  });

  it.each([
    null,
    '',
    'https://evil.example/studio',
    '//evil.example/studio',
    '/experiences',
    '/studio-evil',
    '/studio/../experiences',
    '/studio/%2e%2e/experiences',
    '/studio/%252e%252e/experiences',
    '/studio\\evil',
    '/studio/\nhttps://evil.example',
    '/studio//evil',
  ])('rejects an unsafe or non-Studio destination %s', (url) => {
    expect(safeStudioReturnUrl(url)).toBe('/studio');
  });
});
