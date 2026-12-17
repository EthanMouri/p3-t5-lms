/** @file Displays an optional YouTube player and a clickable YouTube link. */

import { LuVideo } from 'react-icons/lu';
import { getYouTubeVideo } from '../../utils/youtube';
import CollapsibleLessonSection from './CollapsibleLessonSection';

/** The lesson name for the player title, and its optional video address. */
type LessonVideoSectionProps = { lessonName: string; videoUrl?: string };

/**
 * Displays accepted YouTube links inside a collapsible section.
 * The external link remains available if the player cannot play the video.
 */
export default function LessonVideoSection({
  lessonName,
  videoUrl,
}: LessonVideoSectionProps) {
  const video = getYouTubeVideo(videoUrl);
  if (!video) return null;

  return (
    <CollapsibleLessonSection title="Video lecture" icon={<LuVideo />}>
      {video.embedUrl && (
        <iframe
          className="lesson-video"
          src={video.embedUrl}
          title={`Video lecture for ${lessonName}`}
          loading="lazy"
          referrerPolicy="strict-origin-when-cross-origin"
          allow="encrypted-media; picture-in-picture; fullscreen"
          allowFullScreen
        />
      )}
      <a
        className="lesson-video-link"
        href={video.originalUrl}
        target="_blank"
        rel="noopener noreferrer"
      >
        Open video on YouTube
      </a>
    </CollapsibleLessonSection>
  );
}
