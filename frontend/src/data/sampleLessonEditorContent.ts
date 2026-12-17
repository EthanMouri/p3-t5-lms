/** @file Supplies a small rich document for trying the editor without a backend. */

import type { JSONContent } from "@tiptap/core";

/** Tiptap's JSON describes the content; teachers will create it using the toolbar. */
export const sampleLessonEditorContent: JSONContent = {
  type: "doc",
  content: [
    {
      type: "heading",
      attrs: { level: 2 },
      content: [{ type: "text", text: "Give your lesson room to explain" }],
    },
    {
      type: "paragraph",
      content: [
        { type: "text", text: "Select a few words and try " },
        { type: "text", text: "bold", marks: [{ type: "bold" }] },
        { type: "text", text: ", " },
        { type: "text", text: "italic", marks: [{ type: "italic" }] },
        {
          type: "text",
          text: ", or a heading. You can write naturally and use the toolbar to organize your explanation.",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        { type: "text", text: "An inline example: " },
        {
          type: "text",
          text: "int lessonCount = 3;",
          marks: [{ type: "code", attrs: { language: "java" } }],
        },
        {
          type: "text",
          text: ". Click inside the snippet to choose its language.",
        },
      ],
    },
    {
      type: "heading",
      attrs: { level: 3 },
      content: [{ type: "text", text: "A small example: Java variables" }],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "A variable gives a name to a value. This example stores a student's name and the number of lessons they have completed.",
        },
      ],
    },
    {
      type: "codeBlock",
      attrs: { language: "java" },
      content: [
        {
          type: "text",
          text: 'String studentName = "Alex";\nint completedLessons = 2;\ncompletedLessons = completedLessons + 1;\nSystem.out.println(studentName);',
        },
      ],
    },
    {
      type: "blockquote",
      content: [
        {
          type: "paragraph",
          content: [
            {
              type: "text",
              text: "Choose names that explain what a value means. completedLessons is easier to understand than x.",
            },
          ],
        },
      ],
    },
    {
      type: "heading",
      attrs: { level: 3 },
      content: [{ type: "text", text: "Compare common types" }],
    },
    {
      type: "table",
      content: [
        {
          type: "tableRow",
          content: ["Type", "Use", "Example"].map((text) => ({
            type: "tableHeader",
            content: [{ type: "paragraph", content: [{ type: "text", text }] }],
          })),
        },
        {
          type: "tableRow",
          content: ["String", "Text", '"Alex"'].map((text) => ({
            type: "tableCell",
            content: [{ type: "paragraph", content: [{ type: "text", text }] }],
          })),
        },
        {
          type: "tableRow",
          content: ["int", "Whole numbers", "2"].map((text) => ({
            type: "tableCell",
            content: [{ type: "paragraph", content: [{ type: "text", text }] }],
          })),
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "Add your own explanation below. Try inserting a list, image, or another code example.",
        },
      ],
    },
    { type: "paragraph" },
  ],
};
