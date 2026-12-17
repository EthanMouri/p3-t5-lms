/**
 * @file Lets TypeScript accept Prism's language and plugin imports.
 * The imports in LessonCodeBlock load the actual highlighting behavior.
 */

declare module "prismjs/components/prism-markup";
declare module "prismjs/components/prism-css";
declare module "prismjs/components/prism-clike";
declare module "prismjs/components/prism-javascript";
declare module "prismjs/components/prism-java";
declare module "prismjs/components/prism-c";
declare module "prismjs/components/prism-cpp";
declare module "prismjs/components/prism-csharp";
declare module "prismjs/components/prism-python";
declare module "prismjs/components/prism-typescript";
declare module "prismjs/components/prism-nasm";
declare module "prismjs/components/prism-sql";
declare module "prismjs/plugins/line-numbers/prism-line-numbers";
declare module "prismjs/plugins/match-braces/prism-match-braces";
