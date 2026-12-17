import type { Curriculum } from './curriculum';

/**
 * Seed curricula for demo mode. Each bundles existing course IDs into an
 * ordered program.
 */
export const seedCurricula: Curriculum[] = [
  {
    id: 1,
    title: 'Full-Stack Developer Path',
    description:
      'Go from fundamentals to shipping complete web applications — JavaScript foundations, Spring Boot REST APIs, React with TypeScript, and the SQL to back it all.',
    category: 'Development',
    level: 'Intermediate',
    courseIds: [2, 8, 9, 10],
    theme: ['#93c5fd', '#2563eb'],
  },
  {
    id: 2,
    title: 'Product & Design Track',
    description:
      'Learn to research, design, and ship products people love — UX fundamentals, reusable design systems, and the product management to tie it together.',
    category: 'Design',
    level: 'Beginner',
    courseIds: [1, 12, 5],
    theme: ['#c4b5fd', '#7c3aed'],
  },
  {
    id: 3,
    title: 'Data & Cloud Engineering',
    description:
      'Build and run data-driven systems at scale — data science and machine learning, SQL, cloud architecture, and AWS certification prep.',
    category: 'Data Science',
    level: 'Advanced',
    courseIds: [3, 10, 4, 11],
    theme: ['#6ee7b7', '#059669'],
  },
  {
    id: 4,
    title: 'Cybersecurity Foundations',
    description:
      'Start a security career on solid ground — core cybersecurity practices and the cloud architecture the modern stack runs on.',
    category: 'Security',
    level: 'Beginner',
    courseIds: [7, 4],
    theme: ['#fca5a5', '#dc2626'],
  },
];
