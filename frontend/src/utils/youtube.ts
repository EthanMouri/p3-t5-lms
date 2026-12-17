/**
 * @file Validates lesson YouTube links and prepares optional embed addresses.
 * Keeps a clickable link even when a valid YouTube URL format isn't converted.
 */

/** An accepted YouTube address and an optional player address. */
export type YouTubeVideo = { originalUrl: string; embedUrl: string | null };

/**
 * Accepts HTTPS YouTube links and converts known video URL formats.
 * Checks URL structure, not whether a video exists or permits embedding.
 * @param videoUrl - The optional URL supplied in the lesson.
 * @returns Link information, or null when the input is missing or rejected.
 */
export function getYouTubeVideo(videoUrl?: string): YouTubeVideo | null {
  if (!videoUrl?.trim()) return null;
  try {
    const url = new URL(videoUrl.trim());
    const allowedHosts = [
      "youtube.com",
      "www.youtube.com",
      "m.youtube.com",
      "youtu.be",
    ];
    if (
      url.protocol !== "https:" ||
      !allowedHosts.includes(url.hostname) ||
      url.username ||
      url.password ||
      url.port
    )
      return null;

    let videoId: string | null = null;
    if (url.hostname === "youtu.be") videoId = url.pathname.slice(1);
    else if (url.pathname === "/watch") videoId = url.searchParams.get("v");
    else if (
      url.pathname.startsWith("/embed/") ||
      url.pathname.startsWith("/shorts/")
    )
      videoId = url.pathname.split("/")[2];
    else return { originalUrl: url.href, embedUrl: null };

    if (!videoId || !/^[a-zA-Z0-9_-]{11}$/.test(videoId)) return null;
    return {
      originalUrl: url.href,
      embedUrl: `https://www.youtube.com/embed/${videoId}`,
    };
  } catch {
    return null;
  }
}
