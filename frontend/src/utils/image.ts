/** @file Checks external image addresses used in lesson diagram markers. */

/**
 * Accepts a complete HTTPS address without embedded login details.
 * This checks the URL format, not image availability or the server's response.
 * @param value - The address supplied in a diagram marker.
 * @returns The normalized address, or null when the address is rejected.
 */
export function getImageUrl(value: string): string | null {
  try {
    const url = new URL(value.trim());
    if (url.protocol !== 'https:' || url.username || url.password) return null;
    return url.href;
  } catch {
    return null;
  }
}
