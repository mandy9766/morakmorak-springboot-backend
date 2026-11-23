export function mediaUrl(url?: string | null): string {
  if (!url) return ''
  try {
    const parsed = new URL(url)
    if (
      (parsed.hostname === 'localhost' || parsed.hostname === '127.0.0.1') &&
      parsed.pathname.startsWith('/static/')
    ) {
      return `${parsed.pathname}${parsed.search}${parsed.hash}`
    }
  } catch {
    // Relative paths are already usable by Vite proxy and production same-origin serving.
  }
  return url
}
