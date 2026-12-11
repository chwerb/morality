/** Never pass a caller-supplied URL directly to Router.navigateByUrl after sign-in. */
export function safeStudioReturnUrl(value: string | null): string {
  const fallback = '/studio';
  if (!value || /[\\\u0000-\u0020\u007f]/.test(value)) return fallback;

  const path = value.split(/[?#]/, 1)[0];
  // Authentication returns only to Studio. Encoded paths and dot segments are not
  // needed by its opaque identifiers and can be interpreted differently by URL parsers.
  if (
    (path !== '/studio' && !path.startsWith('/studio/')) ||
    /[%();]/.test(path) ||
    path.includes('//') ||
    path.split('/').some((segment) => segment === '.' || segment === '..')
  ) {
    return fallback;
  }
  return value;
}

/** Only routes owned by the public participation flow are valid return targets. */
export function participantReturnUrl(value: string | null): string | null {
  if (!value || /[\\\u0000-\u0020\u007f]/.test(value)) return null;
  const path = value.split(/[?#]/, 1)[0];
  return /^\/(?:journey|experiences(?:\/[A-Za-z0-9_-]+)?|play\/[A-Za-z0-9_-]+)$/.test(path)
    ? value
    : null;
}

export function accountReturnUrl(value: string, role: 'WRITER' | 'READER'): string {
  return (
    participantReturnUrl(value) ?? (role === 'WRITER' ? safeStudioReturnUrl(value) : '/experiences')
  );
}
