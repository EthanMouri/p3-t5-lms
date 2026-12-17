/** Static questions used only on the temporary module demo route, never live courses. */
import type { Answers, Question } from "./assessment";
type Assessment = {
  id: number;
  courseId: number;
  moduleId: string;
  title: string;
  description: string;
  questions: Question[];
  startAt?: string | null;
  dueAt?: string | null;
};

// The correct option IDs are used only by the mock assessment service.
type DemoQuiz = {
  id: number;
  courseId: number;
  moduleId: string;
  title: string;
  questions: [
    id: string,
    prompt: string,
    options: [id: string, label: string][],
    answer: string,
  ][];
};

const quizzes: DemoQuiz[] = [
  {
    id: 2,
    courseId: 1,
    moduleId: "course-review",
    title: "Introduction to UI/UX Design Assessment",
    questions: [
      [
        "q1",
        "What is the main purpose of a low-fidelity wireframe?",
        [
          ["a", "To measure server performance"],
          ["b", "To finalize the brand palette"],
          ["c", "To plan layout and information hierarchy"],
        ],
        "c",
      ],
      [
        "q2",
        "Which method observes whether users can complete a task?",
        [
          ["a", "Usability testing"],
          ["b", "Asset compression"],
          ["c", "Database profiling"],
        ],
        "a",
      ],
      [
        "q3",
        "What does a user persona represent?",
        [
          ["a", "The project budget"],
          ["b", "A research-informed user group"],
          ["c", "A set of brand colors"],
        ],
        "b",
      ],
      [
        "q4",
        "Which choice improves keyboard accessibility?",
        [
          ["a", "Hover-only navigation"],
          ["b", "Removing tab stops from all controls"],
          ["c", "Visible focus indicators"],
        ],
        "c",
      ],
      [
        "q5",
        "What does a clickable prototype help a team evaluate?",
        [
          ["a", "How users move through a flow"],
          ["b", "How much database storage is available"],
          ["c", "Which font files compress best"],
        ],
        "a",
      ],
    ],
  },
  {
    id: 3,
    courseId: 2,
    moduleId: "course-review",
    title: "Full Stack JavaScript Development Assessment",
    questions: [
      [
        "q1",
        "What passes data from an HTTP client to a server as JSON?",
        [
          ["a", "A request body"],
          ["b", "A CSS selector"],
          ["c", "A browser bookmark"],
        ],
        "a",
      ],
      [
        "q2",
        "Which browser API makes HTTP requests and returns a promise?",
        [
          ["a", "setTimeout"],
          ["b", "fetch"],
          ["c", "querySelector"],
        ],
        "b",
      ],
      [
        "q3",
        "Where should database credentials normally be kept?",
        [
          ["a", "In the browser bundle"],
          ["b", "In an HTML data attribute"],
          ["c", "On the server"],
        ],
        "c",
      ],
      [
        "q4",
        "Which code often handles requests for a particular URL on the server?",
        [
          ["a", "A route handler"],
          ["b", "A CSS reset"],
          ["c", "An image manifest"],
        ],
        "a",
      ],
      [
        "q5",
        "What should a server do with untrusted form input?",
        [
          ["a", "Assume the browser checked it"],
          ["b", "Validate it on the server"],
          ["c", "Treat it as application configuration"],
        ],
        "b",
      ],
    ],
  },
  {
    id: 4,
    courseId: 3,
    moduleId: "course-review",
    title: "Data Science & Machine Learning Assessment",
    questions: [
      [
        "q1",
        "Why set aside a test dataset?",
        [
          ["a", "To fit the final model repeatedly"],
          ["b", "To measure performance on unseen examples"],
          ["c", "To remove the need for labels"],
        ],
        "b",
      ],
      [
        "q2",
        "Which task predicts a category such as spam or normal?",
        [
          ["a", "Regression"],
          ["b", "Sorting"],
          ["c", "Classification"],
        ],
        "c",
      ],
      [
        "q3",
        "What is a common sign of overfitting?",
        [
          ["a", "Strong training results but weak validation results"],
          ["b", "Identical results on all datasets"],
          ["c", "The training data has numeric features"],
        ],
        "a",
      ],
      [
        "q4",
        "Which metric is the fraction of predicted positives that are actually positive?",
        [
          ["a", "Recall"],
          ["b", "Precision"],
          ["c", "Mean absolute error"],
        ],
        "b",
      ],
      [
        "q5",
        "What is data leakage?",
        [
          ["a", "Keeping a test set separate"],
          ["b", "Splitting data into features and labels"],
          [
            "c",
            "Using information in training that would be unavailable at prediction time",
          ],
        ],
        "c",
      ],
    ],
  },
  {
    id: 5,
    courseId: 4,
    moduleId: "course-review",
    title: "Cloud Architecture Fundamentals Assessment",
    questions: [
      [
        "q1",
        "What does a load balancer do?",
        [
          ["a", "Stores a database backup"],
          ["b", "Assigns permissions to users"],
          ["c", "Distributes traffic across targets"],
        ],
        "c",
      ],
      [
        "q2",
        "What is an availability zone?",
        [
          ["a", "An isolated infrastructure location within a region"],
          ["b", "A global DNS record"],
          ["c", "A storage file format"],
        ],
        "a",
      ],
      [
        "q3",
        "What does horizontal scaling add?",
        [
          ["a", "More RAM to one instance"],
          ["b", "More instances"],
          ["c", "Longer database column names"],
        ],
        "b",
      ],
      [
        "q4",
        "Which storage type suits uploaded images accessed by key?",
        [
          ["a", "CPU registers"],
          ["b", "A process stack"],
          ["c", "Object storage"],
        ],
        "c",
      ],
      [
        "q5",
        "Why deploy across separate availability zones?",
        [
          ["a", "To reduce impact of a zone outage"],
          ["b", "To eliminate all network latency"],
          ["c", "To avoid creating backups"],
        ],
        "a",
      ],
    ],
  },
  {
    id: 6,
    courseId: 5,
    moduleId: "course-review",
    title: "Product Management Mastery Assessment",
    questions: [
      [
        "q1",
        "What should a product goal describe?",
        [
          ["a", "An outcome the team wants to achieve"],
          ["b", "Every implementation task"],
          ["c", "The number of meetings held"],
        ],
        "a",
      ],
      [
        "q2",
        "Which artifact communicates planned product direction over time?",
        [
          ["a", "A bug stack trace"],
          ["b", "A roadmap"],
          ["c", "A database index"],
        ],
        "b",
      ],
      [
        "q3",
        "What helps validate a proposed feature before building it?",
        [
          ["a", "Renaming the backlog"],
          ["b", "Increasing sprint length"],
          ["c", "User interviews or prototype testing"],
        ],
        "c",
      ],
      [
        "q4",
        "Which metric best measures onboarding completion?",
        [
          ["a", "Share of new users who finish onboarding"],
          ["b", "Total code commits"],
          ["c", "Number of support agents"],
        ],
        "a",
      ],
      [
        "q5",
        "When comparing two feature ideas, what should you weigh?",
        [
          ["a", "Which title is shortest"],
          ["b", "Expected user impact and effort"],
          ["c", "Which one was suggested first"],
        ],
        "b",
      ],
    ],
  },
  {
    id: 7,
    courseId: 6,
    moduleId: "course-review",
    title: "Basics of Digital Marketing Strategy Assessment",
    questions: [
      [
        "q1",
        "What does click-through rate divide clicks by?",
        [
          ["a", "Conversions"],
          ["b", "Impressions"],
          ["c", "Campaign budget"],
        ],
        "b",
      ],
      [
        "q2",
        "What do UTM parameters help identify?",
        [
          ["a", "User passwords"],
          ["b", "Page rendering time"],
          ["c", "Traffic sources and campaigns"],
        ],
        "c",
      ],
      [
        "q3",
        "What is a target audience?",
        [
          ["a", "The group a campaign aims to reach"],
          ["b", "Everyone who owns a device"],
          ["c", "The people approving the budget"],
        ],
        "a",
      ],
      [
        "q4",
        "Which channel typically places ads on search results pages?",
        [
          ["a", "Direct mail"],
          ["b", "Paid search"],
          ["c", "Email newsletters"],
        ],
        "b",
      ],
      [
        "q5",
        "If a campaign aims to generate registrations, what should it track?",
        [
          ["a", "Number of image files used"],
          ["b", "Number of scheduled meetings"],
          ["c", "Completed registrations"],
        ],
        "c",
      ],
    ],
  },
  {
    id: 8,
    courseId: 7,
    moduleId: "course-review",
    title: "Advanced Cybersecurity Essentials Assessment",
    questions: [
      [
        "q1",
        "What does least privilege grant?",
        [
          ["a", "Administrator access by default"],
          ["b", "Permanent access to every resource"],
          ["c", "Only permissions needed for a task"],
        ],
        "c",
      ],
      [
        "q2",
        "What is an example of a second authentication factor?",
        [
          ["a", "A registered security key"],
          ["b", "A second password"],
          ["c", "A password hint"],
        ],
        "a",
      ],
      [
        "q3",
        "Why test backup restoration regularly?",
        [
          ["a", "To make accounts expire faster"],
          ["b", "To verify data can be recovered"],
          ["c", "To prevent every outage"],
        ],
        "b",
      ],
      [
        "q4",
        "What does incident containment aim to do?",
        [
          ["a", "Replace all documentation"],
          ["b", "Erase every log entry"],
          ["c", "Limit the spread and impact of an incident"],
        ],
        "c",
      ],
      [
        "q5",
        "Why centrally collect security logs?",
        [
          ["a", "To correlate events across systems"],
          ["b", "To bypass access controls"],
          ["c", "To avoid recording timestamps"],
        ],
        "a",
      ],
    ],
  },
  {
    id: 1,
    courseId: 8,
    moduleId: "rest-fundamentals",
    title: "REST API Fundamentals",
    questions: [
      [
        "read",
        "Which HTTP method retrieves an existing resource?",
        [
          ["post", "POST"],
          ["get", "GET"],
          ["delete", "DELETE"],
        ],
        "get",
      ],
      [
        "created",
        "Which response status indicates that a resource was created?",
        [
          ["200", "200 OK"],
          ["204", "204 No Content"],
          ["201", "201 Created"],
        ],
        "201",
      ],
      [
        "missing",
        "Which response status indicates that a requested resource could not be found?",
        [
          ["404", "404 Not Found"],
          ["400", "400 Bad Request"],
          ["500", "500 Internal Server Error"],
        ],
        "404",
      ],
      [
        "q4",
        "Which Spring annotation marks a class as a REST controller?",
        [
          ["a", "@RestController"],
          ["b", "@Entity"],
          ["c", "@Bean"],
        ],
        "a",
      ],
      [
        "q5",
        "Which annotation binds a URL path segment to a controller parameter?",
        [
          ["a", "@RequestBody"],
          ["b", "@PathVariable"],
          ["c", "@Autowired"],
        ],
        "b",
      ],
    ],
  },
  {
    id: 10,
    courseId: 9,
    moduleId: "course-review",
    title: "React with TypeScript Assessment",
    questions: [
      [
        "q1",
        "What is the purpose of a React props type?",
        [
          ["a", "To define global CSS"],
          ["b", "To specify the inputs a component accepts"],
          ["c", "To replace the component's state"],
        ],
        "b",
      ],
      [
        "q2",
        "Which hook stores local component state?",
        [
          ["a", "useId"],
          ["b", "useRef"],
          ["c", "useState"],
        ],
        "c",
      ],
      [
        "q3",
        "What does the TypeScript union string or number allow?",
        [
          ["a", "Either a string or a number"],
          ["b", "Only a value that is both types"],
          ["c", "Any object"],
        ],
        "a",
      ],
      [
        "q4",
        "Which event is commonly handled to update a controlled text input?",
        [
          ["a", "onScroll"],
          ["b", "onChange"],
          ["c", "onLoad"],
        ],
        "b",
      ],
      [
        "q5",
        "Why give each item a stable key when rendering a list?",
        [
          ["a", "To encrypt the item text"],
          ["b", "To make the list sort itself"],
          ["c", "To help React track items between renders"],
        ],
        "c",
      ],
    ],
  },
  {
    id: 11,
    courseId: 10,
    moduleId: "course-review",
    title: "SQL for Analysts Assessment",
    questions: [
      [
        "q1",
        "Which clause filters rows before aggregation?",
        [
          ["a", "HAVING"],
          ["b", "ORDER BY"],
          ["c", "WHERE"],
        ],
        "c",
      ],
      [
        "q2",
        "What does COUNT(column_name) count?",
        [
          ["a", "Rows where that column is non-NULL"],
          ["b", "Only distinct values"],
          ["c", "Every row including NULL values"],
        ],
        "a",
      ],
      [
        "q3",
        "Which join keeps unmatched rows from the left table?",
        [
          ["a", "INNER JOIN"],
          ["b", "LEFT JOIN"],
          ["c", "CROSS JOIN"],
        ],
        "b",
      ],
      [
        "q4",
        "Which clause forms groups for aggregate calculations?",
        [
          ["a", "DISTINCT"],
          ["b", "LIMIT"],
          ["c", "GROUP BY"],
        ],
        "c",
      ],
      [
        "q5",
        "Which clause filters groups after aggregate calculations?",
        [
          ["a", "HAVING"],
          ["b", "WHERE"],
          ["c", "FROM"],
        ],
        "a",
      ],
    ],
  },
  {
    id: 12,
    courseId: 11,
    moduleId: "course-review",
    title: "AWS Certified Cloud Practitioner Prep Assessment",
    questions: [
      [
        "q1",
        "Which AWS service provides object storage?",
        [
          ["a", "Amazon S3"],
          ["b", "Amazon EC2"],
          ["c", "Amazon Route 53"],
        ],
        "a",
      ],
      [
        "q2",
        "Which AWS service runs on-demand virtual machines?",
        [
          ["a", "Amazon S3"],
          ["b", "Amazon EC2"],
          ["c", "Amazon CloudFront"],
        ],
        "b",
      ],
      [
        "q3",
        "Which security responsibility does AWS handle for AWS-managed infrastructure?",
        [
          ["a", "Customer IAM policy design"],
          ["b", "Customer account password selection"],
          ["c", "Physical security of the data center"],
        ],
        "c",
      ],
      [
        "q4",
        "Which service can alert you when AWS costs approach a threshold you set?",
        [
          ["a", "AWS Budgets"],
          ["b", "Amazon VPC"],
          ["c", "Amazon Route 53"],
        ],
        "a",
      ],
      [
        "q5",
        "What does IAM primarily manage?",
        [
          ["a", "Database backups"],
          ["b", "Identities and access permissions"],
          ["c", "Virtual machine images"],
        ],
        "b",
      ],
    ],
  },
  {
    id: 13,
    courseId: 12,
    moduleId: "course-review",
    title: "Design Systems in Figma Assessment",
    questions: [
      [
        "q1",
        "What does changing a main component generally update?",
        [
          ["a", "Every unrelated frame in the document"],
          ["b", "Its instances unless affected properties are overridden"],
          ["c", "Only the file name"],
        ],
        "b",
      ],
      [
        "q2",
        "What do variants group together?",
        [
          ["a", "Exported images by file size"],
          ["b", "Every page in a document"],
          ["c", "Related versions of a component"],
        ],
        "c",
      ],
      [
        "q3",
        "Which Figma feature can adjust spacing as items are added to a layout?",
        [
          ["a", "Auto layout"],
          ["b", "Prototype preview"],
          ["c", "Vector outlining"],
        ],
        "a",
      ],
      [
        "q4",
        "Why define shared color styles or variables?",
        [
          ["a", "To turn design layers into SQL rows"],
          ["b", "To reuse and update colors consistently"],
          ["c", "To remove the need for contrast"],
        ],
        "b",
      ],
      [
        "q5",
        "Which is a good example of a component variant?",
        [
          ["a", "A separate unrelated page"],
          ["b", "An export filename extension"],
          ["c", "A button in default and disabled states"],
        ],
        "c",
      ],
    ],
  },
  {
    id: 14,
    courseId: 13,
    moduleId: "course-review",
    title: "Growth Marketing Analytics Assessment",
    questions: [
      [
        "q1",
        "If 200 visitors produce 10 sign-ups, what is the sign-up conversion rate?",
        [
          ["a", "10%"],
          ["b", "20%"],
          ["c", "5%"],
        ],
        "c",
      ],
      [
        "q2",
        "What is a cohort in growth analytics?",
        [
          ["a", "A group that shares a characteristic such as sign-up month"],
          ["b", "A random metric label"],
          ["c", "A page layout template"],
        ],
        "a",
      ],
      [
        "q3",
        "What makes a controlled A/B test useful?",
        [
          ["a", "Each person sees a different random goal"],
          ["b", "Comparable groups receive different variants"],
          ["c", "Only the winning group is measured"],
        ],
        "b",
      ],
      [
        "q4",
        "What does acquisition cost per customer usually divide spending by?",
        [
          ["a", "Number of existing employees"],
          ["b", "Number of published ads"],
          ["c", "Number of new customers acquired"],
        ],
        "c",
      ],
      [
        "q5",
        "What does retention measure?",
        [
          ["a", "How many users return or remain active over time"],
          ["b", "How quickly pages render"],
          ["c", "How many ads were submitted for review"],
        ],
        "a",
      ],
    ],
  },
  {
    id: 15,
    courseId: 14,
    moduleId: "course-review",
    title: "Agile Leadership Assessment",
    questions: [
      [
        "q1",
        "What is the purpose of a sprint retrospective?",
        [
          ["a", "Improve how the team works"],
          ["b", "Approve individual vacation requests"],
          ["c", "Replace the product backlog with a release plan"],
        ],
        "a",
      ],
      [
        "q2",
        "How should a leader respond when a teammate identifies a blocker?",
        [
          ["a", "Wait until the next quarter"],
          ["b", "Help remove it or connect the teammate with someone who can"],
          ["c", "Assign more unrelated tasks"],
        ],
        "b",
      ],
      [
        "q3",
        "What does a sprint goal give the team?",
        [
          ["a", "A permanent allocation of tasks"],
          ["b", "A measure of individual hours worked"],
          ["c", "A shared objective for the sprint"],
        ],
        "c",
      ],
      [
        "q4",
        "When should a team inspect feedback on a working increment?",
        [
          ["a", "Throughout delivery as feedback becomes available"],
          ["b", "Only after the project ends"],
          ["c", "Only before the first sprint"],
        ],
        "a",
      ],
      [
        "q5",
        "What does a work-in-progress limit help reduce?",
        [
          ["a", "Customer feedback"],
          ["b", "Excess multitasking and stalled work"],
          ["c", "Visibility into the workload"],
        ],
        "b",
      ],
    ],
  },
];

export const demoAssessments: Assessment[] = quizzes.map(
  ({ questions, ...quiz }) => ({
    ...quiz,
    description: "Choose one answer for each of the five questions.",
    questions: questions.map(([id, prompt, options]) => ({
      id,
      prompt,
      options: options.map(([optionId, label]) => ({ id: optionId, label })),
    })),
  }),
);

export const demoAnswerKeys: Record<number, Answers> = Object.fromEntries(
  quizzes.map((quiz) => [
    quiz.id,
    Object.fromEntries(quiz.questions.map(([id, , , answer]) => [id, answer])),
  ]),
);
