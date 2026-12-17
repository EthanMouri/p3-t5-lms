/** @file Connects sample rich content and practice questions into one complete lesson. */

import type { Lesson } from "../interfaces/Lessons/Lesson";
import {
  sampleTopicExplanation,
  sampleRealWorldExample,
  sampleImplementation,
  samplePracticeActivity,
  samplePracticeSolution,
} from "./sampleLessonContent";

/** The module ID matches sampleCourseModule; the lesson ID is referenced in its items. */
export const sampleLesson: Lesson = {
  id: "java-variables-introduction",
  moduleId: 1,
  name: "Java Variables Introduction",
  learningObjectives: [
    "Explain what a variable is.",
    "Declare and initialize variables using suitable data types.",
    "Read and update the values stored in variables.",
    "Explain the difference between assigning and comparing values.",
  ],
  description: sampleTopicExplanation,
  videoUrl: "https://www.youtube.com/watch?v=3Bf2Y9NBcck",
  realWorldExample: sampleRealWorldExample,
  implementation: sampleImplementation,
  practiceActivity: samplePracticeActivity,
  practiceSolution: samplePracticeSolution,
  practiceQuestions: [
    {
      id: "variable-purpose",
      prompt: "What is a variable used for?",
      options: [
        {
          id: "delete",
          text: "Automatically deleting code that is no longer needed.",
        },
        {
          id: "store",
          text: "Giving a name to a value the program uses.",
        },
        {
          id: "compile",
          text: "Turning every statement into a separate program.",
        },
        {
          id: "stop",
          text: "Stopping the program whenever a value changes.",
        },
      ],
      correctOptionId: "store",
    },
    {
      id: "boolean-values",
      prompt: "Can a boolean variable hold true or false?",
      options: [
        {
          id: "yes",
          text: "Yes. Those are the two boolean values.",
        },
        {
          id: "no",
          text: "No. A boolean stores any whole number.",
        },
      ],
      correctOptionId: "yes",
    },
    {
      id: "increment-result",
      prompt:
        "completedLessons starts at 4. After completedLessons = completedLessons + 1;, what value does it hold?",
      options: [
        {
          id: "three",
          text: "3",
        },
        {
          id: "four",
          text: "4",
        },
        {
          id: "five",
          text: "5",
        },
        {
          id: "forty-one",
          text: "41",
        },
        {
          id: "error",
          text: "The assignment always causes an error.",
        },
      ],
      correctOptionId: "five",
    },
  ],
};
