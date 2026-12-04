import { safeStudioReturnUrl } from './auth-navigation';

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
