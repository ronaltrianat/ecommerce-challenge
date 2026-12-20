/** Accepts only in-app absolute paths, so a crafted `returnUrl` cannot redirect to another site. */
export function safeReturnUrl(url: string | null | undefined, fallback = '/'): string {
  return url && url.startsWith('/') && !url.startsWith('//') && !url.includes('\\')
    ? url
    : fallback;
}
