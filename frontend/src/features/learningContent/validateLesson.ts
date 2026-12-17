/** @file Checks lesson fields before browser saving or publishing. */
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import { hasLessonContent } from "../../utils/Lessons/hasLessonContent";
import { getYouTubeVideo } from "../../utils/youtube";

/** Returns field messages that the form and storage service can both use. */
export function validateLesson(lesson: Lesson): string[] {
  const errors: string[] = [];
  if (!lesson.name.trim()) errors.push("Enter a lesson name.");
  if (
    !lesson.learningObjectives.length ||
    lesson.learningObjectives.some((text) => !text.trim())
  )
    errors.push(
      "Enter at least one learning objective and fill every objective field.",
    );
  if (!hasLessonContent(lesson.description))
    errors.push("Add a topic explanation.");
  if (lesson.videoUrl?.trim() && !getYouTubeVideo(lesson.videoUrl))
    errors.push("Enter a valid HTTPS YouTube video URL.");
  if (
    hasLessonContent(lesson.practiceSolution) &&
    !hasLessonContent(lesson.practiceActivity)
  )
    errors.push("Add a practice activity before including its solution.");
  const questionIds = new Set<string>();
  lesson.practiceQuestions?.forEach((question, index) => {
    const prefix = `Practice question ${index + 1}: `;
    if (!question.id || questionIds.has(question.id))
      errors.push(prefix + "question IDs must be unique.");
    questionIds.add(question.id);
    if (!question.prompt.trim()) errors.push(prefix + "enter a question.");
    if (question.options.length < 2)
      errors.push(prefix + "include at least two choices.");
    const optionIds = new Set(question.options.map((option) => option.id));
    if (
      optionIds.size !== question.options.length ||
      question.options.some((option) => !option.id)
    )
      errors.push(prefix + "choice IDs must be unique.");
    if (question.options.some((option) => !option.text.trim()))
      errors.push(prefix + "fill every answer choice.");
    if (!optionIds.has(question.correctOptionId))
      errors.push(prefix + "select the correct choice.");
  });
  return errors;
}
