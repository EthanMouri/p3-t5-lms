/** @file Connects the temporary example data to the standalone lesson page. */

import LessonPage from './LessonPage';
import { sampleLesson } from '../../data/sampleLesson';

/** Displays the example lesson without needing an API or database. */
export default function LessonPreviewPage() {
  return (
    <>
      <LessonPage lesson={sampleLesson} backTo="/" backLabel="Back to home" />
      <footer className="lesson-example-credits">
        Example diagrams by Amcaporn:{' '}
        <a href="https://commons.wikimedia.org/wiki/File:Variable_example.jpg">diagram one</a>
        {' and '}
        <a href="https://commons.wikimedia.org/wiki/File:Variable_example2.jpg">diagram two</a>.
        {' '}Shown unchanged under{' '}
        <a href="https://creativecommons.org/licenses/by-sa/4.0/">CC BY-SA 4.0</a>.
      </footer>
    </>
  );
}

