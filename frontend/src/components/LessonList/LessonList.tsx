import { useMemo, useState } from 'react';
import { Link } from 'react-router';
import { LuChevronDown } from 'react-icons/lu';

const lessonListStyles = String.raw`
.lesson-list {
  width: 100%;
  max-width: 1000px;
  margin: 0 auto;
  color: #16161d;
}

.lesson-list__header {
  margin-bottom: 28px;
}

.lesson-list__header h1 {
  margin: 0;
  font-size: 1.65rem;
  line-height: 1.25;
}

.lesson-list__section {
  margin-bottom: 28px;
}

.lesson-list__section h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 12px;
  font-size: 1.1rem;
}

.lesson-list__toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  padding: 4px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #056b9f;
  font: inherit;
  font-size: 0.8rem;
  cursor: pointer;
}

.lesson-list__toggle:hover,
.lesson-list__toggle:focus-visible {
  background: #e8f5fc;
  outline: none;
}

.lesson-list__toggle[aria-expanded="false"] svg {
  transform: rotate(-90deg);
}

.lesson-list__count {
  display: inline-grid;
  min-width: 24px;
  height: 24px;
  place-items: center;
  padding: 0 6px;
  border-radius: 999px;
  background: #e8f5fc;
  color: #056b9f;
  font-size: 0.75rem;
}

.lesson-list__items {
  overflow: visible;
  border: 1px solid #d8dee5;
  border-radius: 10px;
  background: #fff;
}

.lesson-list__column-headings,
.lesson-list__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(110px, 160px) minmax(100px, 140px) minmax(104px, max-content);
  align-items: center;
  gap: 16px;
  padding: 12px 16px;
}

.lesson-list__column-headings {
  border-bottom: 1px solid #e6e9ed;
  color: #59636e;
  font-size: 0.8rem;
  font-weight: 600;
}

.lesson-list__row {
  position: relative;
  min-height: 58px;
}

.lesson-list__item + .lesson-list__item {
  border-top: 1px solid #e6e9ed;
}

.lesson-list__name {
  min-width: 0;
}

.lesson-list__title {
  overflow-wrap: anywhere;
  font-weight: 500;
}

.lesson-list__class {
  display: block;
  margin-top: 3px;
  color: #59636e;
  font-size: 0.8rem;
}

.lesson-list__due-date,
.lesson-list__points {
  color: #424b55;
  font-size: 0.9rem;
}

.lesson-list__points {
  font-variant-numeric: tabular-nums;
}

.lesson-list__feedback {
  flex-shrink: 0;
}

.lesson-list__actions {
  position: relative;
  display: flex;
  min-width: max-content;
  align-items: center;
  justify-self: end;
  gap: 8px;
  white-space: nowrap;
}

.lesson-list__view-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 56px;
  min-height: 32px;
  padding: 0 10px;
  border: 1px solid #b9dff2;
  border-radius: 6px;
  background: #e8f5fc;
  color: #056b9f;
  font: inherit;
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  text-decoration: none;
}

.lesson-list__view-button:hover,
.lesson-list__view-button:focus-visible {
  border-color: #056b9f;
  background: #d7effa;
  outline: none;
}

.lesson-list__feedback summary {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border-radius: 6px;
  color: #056b9f;
  cursor: pointer;
  list-style: none;
}

.lesson-list__feedback summary::-webkit-details-marker {
  display: none;
}

.lesson-list__feedback summary:hover,
.lesson-list__feedback summary:focus-visible {
  background: #e8f5fc;
  outline: none;
}

.lesson-list__feedback[open] summary svg {
  transform: rotate(180deg);
}

.lesson-list__feedback-content {
  position: absolute;
  z-index: 1;
  top: calc(100% + 6px);
  right: 0;
  width: min(320px, 80vw);
  padding: 14px 16px;
  border: 1px solid #d8dee5;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 8px 24px rgb(22 22 29 / 12%);
  font-size: 0.9rem;
}

.lesson-list__feedback-content p {
  margin: 6px 0 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.lesson-list__empty {
  margin: 0;
  padding: 18px 16px;
  color: #59636e;
  font-size: 0.9rem;
}

@media (max-width: 600px) {
  .lesson-list__column-headings {
    display: none;
  }

  .lesson-list__row {
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 6px 12px;
  }

  .lesson-list__name {
    grid-column: 1;
  }

  .lesson-list__due-date {
    grid-column: 1;
    font-size: 0.8rem;
  }

  .lesson-list__points {
    grid-column: 2;
    grid-row: 1;
    text-align: right;
  }

  .lesson-list__actions {
    grid-column: 2;
    grid-row: 2;
    justify-self: end;
  }
}
`;

export interface LessonListItem {
  id: string | number;
  type: 'lesson' | 'assignment';
  name: string;
  Class: string;
  lessonRoute: string;
  dueDate: string | Date | null;
  createdAt?: string | Date | null;
  totalPoints: number | null;
  earnedPoints?: number | null;
  feedback?: string | null;
  isArchived: boolean;
  isCompleted: boolean;
}

interface LessonListProps {
  items: LessonListItem[];
  currentTime: number;
  isStudent: boolean;
}

type LessonGroup =
  | 'late'
  | 'current'
  | 'completed'
  | 'lessons'
  | 'oldAssignments'
  | 'currentAssignments'
  | 'archived';

const groupLabels: Record<LessonGroup, string> = {
  late: 'Late Assignments',
  current: 'Current Lessons & Assignments',
  completed: 'Completed Assignments and Lessons',
  lessons: 'Lessons',
  oldAssignments: 'Old Assignments',
  currentAssignments: 'Current Assignments',
  archived: 'Archived',
};

const studentGroupOrder: LessonGroup[] = ['late', 'current', 'completed', 'archived'];
const teacherGroupOrder: LessonGroup[] = ['lessons', 'oldAssignments', 'currentAssignments', 'archived'];

function getDueTime(dueDate: LessonListItem['dueDate']): number | undefined {
  if (!dueDate) return undefined;
  const timestamp = new Date(dueDate).getTime();
  return Number.isNaN(timestamp) ? undefined : timestamp;
}

function getGroup(item: LessonListItem, now: number, isStudent: boolean): LessonGroup {
  if (isStudent && item.isCompleted) return 'completed';
  if (item.isArchived) return 'archived';

  if (!isStudent && item.type === 'lesson') return 'lessons';

  const dueTime = item.type === 'assignment' ? getDueTime(item.dueDate) : undefined;
  if (isStudent) return dueTime !== undefined && dueTime < now ? 'late' : 'current';
  return dueTime !== undefined && dueTime < now ? 'oldAssignments' : 'currentAssignments';
}

function getCreationTime(createdAt: LessonListItem['createdAt']): number {
  if (!createdAt) return Number.NEGATIVE_INFINITY;
  const timestamp = new Date(createdAt).getTime();
  return Number.isNaN(timestamp) ? Number.NEGATIVE_INFINITY : timestamp;
}

function compareDueDates(a: LessonListItem, b: LessonListItem, descending = false): number {
  const dueA = getDueTime(a.dueDate);
  const dueB = getDueTime(b.dueDate);
  if (dueA === undefined) return dueB === undefined ? 0 : 1;
  if (dueB === undefined) return -1;
  return descending ? dueB - dueA : dueA - dueB;
}

function compareItems(
  group: LessonGroup,
  a: LessonListItem,
  b: LessonListItem,
  currentTime: number,
): number {
  if (group === 'archived') {
    const dueA = getDueTime(a.dueDate);
    const dueB = getDueTime(b.dueDate);
    if (dueA === undefined) return dueB === undefined ? 0 : 1;
    if (dueB === undefined) return -1;
    return Math.abs(dueA - currentTime) - Math.abs(dueB - currentTime);
  }

  if (a.type !== b.type) return a.type === 'assignment' ? -1 : 1;
  if (a.type === 'assignment') {
    return compareDueDates(a, b, group === 'completed' || group === 'oldAssignments');
  }
  return getCreationTime(b.createdAt) - getCreationTime(a.createdAt);
}

function formatDueDate(dueDate: LessonListItem['dueDate']): string {
  const timestamp = getDueTime(dueDate);
  if (timestamp === undefined) return '—';
  return new Date(timestamp).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

function getDateTimeAttribute(dueDate: LessonListItem['dueDate']): string | undefined {
  const timestamp = getDueTime(dueDate);
  return timestamp === undefined ? undefined : new Date(timestamp).toISOString();
}

function LessonRow({
  item,
  group,
  isStudent,
}: {
  item: LessonListItem;
  group: LessonGroup;
  isStudent: boolean;
}) {
  const feedback = item.feedback?.trim();
  const showsEarnedPoints = isStudent && group === 'completed';
  const showsViewButton = !isStudent || group !== 'completed' || item.totalPoints === null;

  return (
    <article className="lesson-list__item">
      <div className="lesson-list__row">
        <div className="lesson-list__name">
          <span className="lesson-list__title">{item.name}</span>
          <span className="lesson-list__class">Class: {item.Class}</span>
        </div>
        <time className="lesson-list__due-date" dateTime={getDateTimeAttribute(item.dueDate)}>
          {formatDueDate(item.dueDate)}
        </time>
        <span className="lesson-list__points" aria-label={showsEarnedPoints ? 'Earned points / total points' : 'Total points'}>
          {showsEarnedPoints
            ? `${item.earnedPoints ?? ''} / ${item.totalPoints ?? ''}`
            : item.totalPoints ?? ''}
        </span>
        <div className="lesson-list__actions">
          {feedback ? (
            <details className="lesson-list__feedback">
              <summary aria-label={`Show feedback for ${item.name}`}>
                <LuChevronDown aria-hidden="true" />
              </summary>
              <div className="lesson-list__feedback-content">
                <strong>Feedback</strong>
                <p>{feedback}</p>
              </div>
            </details>
          ) : null}
          {showsViewButton ? (
            <Link
              className="lesson-list__view-button"
              data-lesson-route={item.lessonRoute}
              to={item.lessonRoute}
              aria-label={`View ${item.name}`}
            >
              View
            </Link>
          ) : null}
        </div>
      </div>
    </article>
  );
}

export default function LessonList({ items, currentTime, isStudent }: LessonListProps) {
  const [expanded, setExpanded] = useState<Record<LessonGroup, boolean>>({
    late: true,
    current: true,
    completed: true,
    lessons: true,
    oldAssignments: true,
    currentAssignments: true,
    archived: true,
  });
  const groupOrder = isStudent ? studentGroupOrder : teacherGroupOrder;
  const groups = useMemo(() => {
    const grouped: Record<LessonGroup, LessonListItem[]> = {
      late: [],
      current: [],
      completed: [],
      lessons: [],
      oldAssignments: [],
      currentAssignments: [],
      archived: [],
    };
    items.forEach((item) => grouped[getGroup(item, currentTime, isStudent)].push(item));
    groupOrder.forEach((group) =>
      grouped[group].sort((a, b) => compareItems(group, a, b, currentTime)),
    );

    return grouped;
  }, [currentTime, isStudent, items, groupOrder]);

  return (
    <section className="lesson-list" aria-labelledby="lesson-list-title">
      <style>{lessonListStyles}</style>
      <header className="lesson-list__header">
        <h1 id="lesson-list-title">Lessons &amp; Assignments</h1>
      </header>

      {groupOrder.map((group) => (
        <section className="lesson-list__section" key={group} aria-labelledby={`lesson-list-${group}`}>
          <h2 id={`lesson-list-${group}`}>
            {groupLabels[group]}
            <span className="lesson-list__count">{groups[group].length}</span>
            <button
              className="lesson-list__toggle"
              type="button"
              aria-expanded={expanded[group]}
              aria-controls={`lesson-list-${group}-content`}
              onClick={() =>
                setExpanded((current) => ({ ...current, [group]: !current[group] }))
              }
            >
              {expanded[group] ? 'Hide' : 'Show'}
              <LuChevronDown aria-hidden="true" />
            </button>
          </h2>
          <div id={`lesson-list-${group}-content`} hidden={!expanded[group]}>
            {groups[group].length ? (
              <div className="lesson-list__items">
                <div className="lesson-list__column-headings" aria-hidden="true">
                  <span>Lesson / Assignment</span>
                  <span>Due date</span>
                  <span>{isStudent && group === 'completed' ? 'Score' : 'Total points'}</span>
                  <span />
                </div>
                {groups[group].map((item) => (
                  <LessonRow key={item.id} item={item} group={group} isStudent={isStudent} />
                ))}
              </div>
            ) : (
              <p className="lesson-list__empty">No {groupLabels[group].toLowerCase()} lessons or assessments.</p>
            )}
          </div>
        </section>
      ))}
    </section>
  );
}
