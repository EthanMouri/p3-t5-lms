/** @file Defines ungraded multiple-choice questions stored with lesson content. */

/** One answer choice. Its ID must be unique within its question. */
export type LessonPracticeOption = {
  id: string;
  text: string;
};

/**
 * A question with one correct choice and at least two options.
 * The first two array entries are required; any number can follow them.
 * IDs must be unique within the lesson, and correctOptionId must name an option.
 */
export type LessonPracticeQuestion = {
  id: string;
  prompt: string;
  options: [LessonPracticeOption, LessonPracticeOption, ...LessonPracticeOption[]];
  correctOptionId: string;
};
