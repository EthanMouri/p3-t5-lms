import { useState } from 'react';
import { saveCourseDraft } from '../../services/courseService';
import type { Course } from '../../types';
import './CreateCourseModal.css';

interface CreateCourseModalProps {
  existing?: Course;
  onClose: () => void;
  onCreated: (course: Course) => void;
}

function dateInput(d: Date) { return new Date(d.getTime() - d.getTimezoneOffset()*60000).toISOString().slice(0,10); }

/** Teacher/admin form for creating a new course (class). Posts to /api/classes. */
export default function CreateCourseModal({ existing, onClose, onCreated }: CreateCourseModalProps) {
  const [title, setTitle] = useState(existing?.title ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [category, setCategory] = useState(existing?.category ?? '');
  const [lessonCount, setLessonCount] = useState(existing?.lessons ?? 0);
  const [durationHours, setDurationHours] = useState(existing?.durationHours ?? 0);
  const [startDate, setStartDate] = useState(existing ? dateInput(existing.startDate) : '');
  const [endDate, setEndDate] = useState(existing ? dateInput(existing.endDate) : '');
  const [errors, setErrors] = useState<{ title?: string; category?: string; dates?: string }>({});
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    const nextErrors: { title?: string; category?: string; dates?: string } = {};
    if (!title.trim()) nextErrors.title = 'Give the course a title.';
    if (!category.trim()) nextErrors.category = 'Give the course a category.';
    if (!startDate || !endDate) nextErrors.dates = 'Pick a start and end date.';
    else if (endDate < dateInput(new Date())) nextErrors.dates = "End date must not be in the past.";
    else if (endDate < startDate) nextErrors.dates = 'End date must not be before the start date.';
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    setSubmitError('');
    try {
      const created = await saveCourseDraft({
        title: title.trim(),
        description: description.trim(),
        category: category.trim(),
        lessonCount,
        durationHours,
        startDate,
        endDate,
      }, existing?.id);
      onCreated(created);
    } catch (failure) {
      setSubmitError(
        failure instanceof Error ? failure.message : 'Could not create the course.',
      );
      setSubmitting(false);
    }
  }

  return (
    <div
      className="create-course-overlay"
      role="dialog"
      aria-modal="true"
      aria-label="Create a course"
      onClick={onClose}
    >
      <div className="create-course-panel" onClick={(e) => e.stopPropagation()}>
        <header className="create-course-head">
          <h2>{existing ? "Edit course" : "Create a draft course"}</h2>
          <button
            type="button"
            className="create-course-close"
            aria-label="Close"
            onClick={onClose}
          >
            ×
          </button>
        </header>

        <form className="create-course-form" onSubmit={handleSubmit}>
          <label className="ccf-field">
            <span>Title</span>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Intro to Databases"
            />
            {errors.title && <p className="ccf-error">{errors.title}</p>}
          </label>

          <label className="ccf-field">
            <span>Category</span>
            <input
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              placeholder="e.g. Computer Science"
            />
            {errors.category && <p className="ccf-error">{errors.category}</p>}
          </label>

          <label className="ccf-field">
            <span>Description</span>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="What will learners get out of this course?"
            />
          </label>

          <div className="ccf-row">
            <label className="ccf-field">
              <span>Lessons</span>
              <input
                type="number"
                min={0}
                value={lessonCount}
                onChange={(e) => setLessonCount(Number(e.target.value))}
              />
            </label>
            <label className="ccf-field">
              <span>Duration (hours)</span>
              <input
                type="number"
                min={0}
                value={durationHours}
                onChange={(e) => setDurationHours(Number(e.target.value))}
              />
            </label>
          </div>

          <div className="ccf-row">
            <label className="ccf-field">
              <span>Start date</span>
              <input
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </label>
            <label className="ccf-field">
              <span>End date</span>
              <input
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
              />
            </label>
          </div>
          {errors.dates && <p className="ccf-error">{errors.dates}</p>}

          {submitError && (
            <p className="ccf-error" role="alert">
              {submitError}
            </p>
          )}

          <div className="create-course-actions">
            <button
              type="button"
              className="btn btn-outline"
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Saving…' : existing ? 'Save changes' : 'Create draft'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
