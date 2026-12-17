/** @file Loads the same Prism languages for lesson editing and reading. */

import Prism from "prismjs";
import "prismjs/components/prism-markup";
import "prismjs/components/prism-css";
import "prismjs/components/prism-clike";
import "prismjs/components/prism-javascript";
import "prismjs/components/prism-java";
import "prismjs/components/prism-c";
import "prismjs/components/prism-cpp";
import "prismjs/components/prism-csharp";
import "prismjs/components/prism-python";
import "prismjs/components/prism-typescript";
import "prismjs/components/prism-nasm";
import "prismjs/components/prism-sql";
import "prismjs/components/prism-bash";

// Each component chooses when to highlight its own content.
Prism.manual = true;

export default Prism;
