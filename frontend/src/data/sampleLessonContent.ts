/** @file Provides rich sample lesson sections; real teachers will create these with the editor. */

import type { LessonContent } from "../interfaces/Lessons/LessonContent";

/** A complete topic explanation with inline code, a diagram, headings, and a type table. */
export const sampleTopicExplanation: LessonContent = {
  type: "doc",
  content: [
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "What a variable does",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "A variable gives a name to a value that a program uses.",
          marks: [
            {
              type: "bold",
            },
          ],
        },
        {
          type: "text",
          text: " Instead of repeating a value throughout your code, you can store it in a variable and refer to it by name. For example, ",
        },
        {
          type: "text",
          text: "studentCount",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " might hold the number of students in a class.",
        },
      ],
    },
    {
      type: "image",
      attrs: {
        src: "https://upload.wikimedia.org/wikipedia/commons/7/7b/Variable_example.jpg",
        alt: "An illustration of storing a value in a variable",
      },
    },
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "Declaring and initializing",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "A variable declaration tells Java the variable's type and name. In the statement ",
        },
        {
          type: "text",
          text: "int studentCount = 12;",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ", ",
        },
        {
          type: "text",
          text: "int",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " is the type, ",
        },
        {
          type: "text",
          text: "studentCount",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " is the name, and 12 is the starting value. Giving a variable its first value is called initialization. The semicolon ends the statement.",
        },
      ],
    },
    {
      type: "codeBlock",
      attrs: {
        language: "java",
      },
      content: [
        {
          type: "text",
          text: "int studentCount = 12;",
        },
      ],
    },
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "Choosing a data type",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "The type determines which values a variable can hold. Use ",
        },
        {
          type: "text",
          text: "int",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " for whole numbers, such as 12. Use ",
        },
        {
          type: "text",
          text: "double",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " for decimal values, such as 4.5. Use ",
        },
        {
          type: "text",
          text: "boolean",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " for ",
        },
        {
          type: "text",
          text: "true",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " or ",
        },
        {
          type: "text",
          text: "false",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ". Use ",
        },
        {
          type: "text",
          text: "char",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " for a single character in single quotes, such as 'A'. Use ",
        },
        {
          type: "text",
          text: "String",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ", with a capital S, for text in ",
        },
        {
          type: "text",
          text: "double",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ' quotes, such as "Java Development".',
        },
      ],
    },
    {
      type: "table",
      content: [
        {
          type: "tableRow",
          content: [
            {
              type: "tableHeader",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Type",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableHeader",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Stores",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableHeader",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Example",
                    },
                  ],
                },
              ],
            },
          ],
        },
        {
          type: "tableRow",
          content: [
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "String",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Text",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: '"Alex"',
                    },
                  ],
                },
              ],
            },
          ],
        },
        {
          type: "tableRow",
          content: [
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "int",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Whole numbers",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "12",
                    },
                  ],
                },
              ],
            },
          ],
        },
        {
          type: "tableRow",
          content: [
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "double",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "Decimal values",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "4.5",
                    },
                  ],
                },
              ],
            },
          ],
        },
        {
          type: "tableRow",
          content: [
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "boolean",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "True or ",
                    },
                    {
                      type: "text",
                      text: "false",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "false",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
          ],
        },
        {
          type: "tableRow",
          content: [
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "char",
                      marks: [
                        {
                          type: "code",
                          attrs: {
                            language: "java",
                          },
                        },
                      ],
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "One character",
                    },
                  ],
                },
              ],
            },
            {
              type: "tableCell",
              content: [
                {
                  type: "paragraph",
                  content: [
                    {
                      type: "text",
                      text: "'A'",
                    },
                  ],
                },
              ],
            },
          ],
        },
      ],
    },
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "Names, values, and updates",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "Choose names that explain what the value means. ",
        },
        {
          type: "text",
          text: "completedLessons",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " is easier to understand than x. Java names are case-sensitive, so ",
        },
        {
          type: "text",
          text: "studentCount",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " and ",
        },
        {
          type: "text",
          text: "StudentCount",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " are different names. A common naming style is camelCase: start with a lowercase letter and capitalize the beginning of each following word.",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "You can read a variable's value by using its name. For example, ",
        },
        {
          type: "text",
          text: "System.out.println(studentCount);",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " prints its current value. You can also use variables in calculations, such as ",
        },
        {
          type: "text",
          text: "completedLessons + 1",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ".",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "To change an existing variable, assign another value to its name. After ",
        },
        {
          type: "text",
          text: "int completedLessons = 2;",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ", the statement ",
        },
        {
          type: "text",
          text: "completedLessons = 3;",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " changes its value to 3. You do not write ",
        },
        {
          type: "text",
          text: "int",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " again because you are updating the existing variable, rather than declaring another one.",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "In an assignment, Java works out the value on the right side of ",
        },
        {
          type: "text",
          text: "=",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " and stores it in the variable on the left. Therefore, ",
        },
        {
          type: "text",
          text: "completedLessons = completedLessons + 1;",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " reads the old value, adds one, and stores the result back in ",
        },
        {
          type: "text",
          text: "completedLessons",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: ".",
        },
      ],
    },
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "Assignment and comparison",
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
              text: "A single equals sign, ",
            },
            {
              type: "text",
              text: "=",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: ", assigns a value. Two equals signs, ",
            },
            {
              type: "text",
              text: "==",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: ", compare values. For example, ",
            },
            {
              type: "text",
              text: "completedLessons == 3",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: " produces ",
            },
            {
              type: "text",
              text: "true",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: " when ",
            },
            {
              type: "text",
              text: "completedLessons",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: " contains 3. Comparing ",
            },
            {
              type: "text",
              text: "String",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: " text has different rules; use ",
            },
            {
              type: "text",
              text: "equals()",
              marks: [
                {
                  type: "code",
                  attrs: {
                    language: "java",
                  },
                },
              ],
            },
            {
              type: "text",
              text: " for text comparisons.",
            },
          ],
        },
      ],
    },
    {
      type: "heading",
      attrs: {
        level: 3,
      },
      content: [
        {
          type: "text",
          text: "Type safety and scope",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: 'The new value must be suitable for the variable\'s type. You cannot assign the text "three" to an ',
        },
        {
          type: "text",
          text: "int",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " variable. Also, a local variable—a variable declared inside a method—must have a value before you read it.",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "Variables also have a scope: the part of your program where their names can be used. A local variable declared inside a pair of braces is available from its declaration to the end of that block. For this lesson, keep your example variables inside the ",
        },
        {
          type: "text",
          text: "main",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " method.",
        },
      ],
    },
  ],
};

/** Additional context using the LMS as a real-world example. */
export const sampleRealWorldExample: LessonContent = {
  type: "doc",
  content: [
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "An LMS needs to remember information while a student studies.",
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "A ",
        },
        {
          type: "text",
          text: "String",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " can hold the student's name. An ",
        },
        {
          type: "text",
          text: "int",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " can hold the number of completed lessons. A ",
        },
        {
          type: "text",
          text: "boolean",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " can hold whether the current lesson is complete.",
        },
      ],
    },
    {
      type: "image",
      attrs: {
        src: "https://upload.wikimedia.org/wikipedia/commons/f/f7/Variable_example2.jpg",
        alt: "A diagram showing how a variable stores a value",
      },
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "When the student finishes a lesson, the program can change ",
        },
        {
          type: "text",
          text: "lessonComplete",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " from ",
        },
        {
          type: "text",
          text: "false",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " to ",
        },
        {
          type: "text",
          text: "true",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " and increase ",
        },
        {
          type: "text",
          text: "completedLessons",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " by one.",
        },
      ],
    },
  ],
};

/** An explanation and a complete Java program in the same document. */
export const sampleImplementation: LessonContent = {
  type: "doc",
  content: [
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "This complete Java program declares three variables, updates two of them, and prints the results. Run it in IntelliJ as Main.java.",
        },
      ],
    },
    {
      type: "codeBlock",
      attrs: {
        language: "java",
      },
      content: [
        {
          type: "text",
          text: 'public class Main {\n    public static void main(String[] args) {\n        String studentName = "Alex";\n        int completedLessons = 2;\n        boolean lessonComplete = false;\n\n        lessonComplete = true;\n        completedLessons = completedLessons + 1;\n\n        System.out.println("Student: " + studentName);\n        System.out.println("Completed lessons: " + completedLessons);\n        System.out.println("Current lesson complete: " + lessonComplete);\n    }\n}',
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "The program prints Alex, 3 completed lessons, and ",
        },
        {
          type: "text",
          text: "true",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " for the current lesson. The variable names stay the same while their stored values change.",
        },
      ],
    },
  ],
};

/** A numbered activity with formatted names and types. */
export const samplePracticeActivity: LessonContent = {
  type: "doc",
  content: [
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "Inside a ",
        },
        {
          type: "text",
          text: "main",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " method:",
        },
      ],
    },
    {
      type: "orderedList",
      attrs: {
        start: 1,
      },
      content: [
        {
          type: "listItem",
          content: [
            {
              type: "paragraph",
              content: [
                {
                  type: "text",
                  text: "Create a ",
                },
                {
                  type: "text",
                  text: "String",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " named ",
                },
                {
                  type: "text",
                  text: "courseName",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: ' with the value "Java Development".',
                },
              ],
            },
          ],
        },
        {
          type: "listItem",
          content: [
            {
              type: "paragraph",
              content: [
                {
                  type: "text",
                  text: "Create an ",
                },
                {
                  type: "text",
                  text: "int",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " named ",
                },
                {
                  type: "text",
                  text: "completedLessons",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " with the value 4.",
                },
              ],
            },
          ],
        },
        {
          type: "listItem",
          content: [
            {
              type: "paragraph",
              content: [
                {
                  type: "text",
                  text: "Increase ",
                },
                {
                  type: "text",
                  text: "completedLessons",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " by one.",
                },
              ],
            },
          ],
        },
        {
          type: "listItem",
          content: [
            {
              type: "paragraph",
              content: [
                {
                  type: "text",
                  text: "Create a ",
                },
                {
                  type: "text",
                  text: "boolean",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " named ",
                },
                {
                  type: "text",
                  text: "courseComplete",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: " with the value ",
                },
                {
                  type: "text",
                  text: "false",
                  marks: [
                    {
                      type: "code",
                      attrs: {
                        language: "java",
                      },
                    },
                  ],
                },
                {
                  type: "text",
                  text: ".",
                },
              ],
            },
          ],
        },
        {
          type: "listItem",
          content: [
            {
              type: "paragraph",
              content: [
                {
                  type: "text",
                  text: "Print all three variables.",
                },
              ],
            },
          ],
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "Before running your code, predict the value that ",
        },
        {
          type: "text",
          text: "completedLessons",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " will print.",
        },
      ],
    },
  ],
};

/** A solution with explanations before and after its code. */
export const samplePracticeSolution: LessonContent = {
  type: "doc",
  content: [
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "One way to complete the activity is shown below. Compare it with your own code after trying the activity.",
        },
      ],
    },
    {
      type: "codeBlock",
      attrs: {
        language: "java",
      },
      content: [
        {
          type: "text",
          text: 'String courseName = "Java Development";\nint completedLessons = 4;\n\ncompletedLessons = completedLessons + 1;\n\nboolean courseComplete = false;\n\nSystem.out.println(courseName);\nSystem.out.println(completedLessons);\nSystem.out.println(courseComplete);\n\n// Output:\n// Java Development\n// 5\n// false',
        },
      ],
    },
    {
      type: "paragraph",
      content: [
        {
          type: "text",
          text: "completedLessons",
          marks: [
            {
              type: "code",
              attrs: {
                language: "java",
              },
            },
          ],
        },
        {
          type: "text",
          text: " prints 5 because the assignment reads the old value, adds one, and stores the new value back in the same variable.",
        },
      ],
    },
  ],
};
