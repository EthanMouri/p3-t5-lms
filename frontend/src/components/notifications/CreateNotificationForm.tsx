import { useState, type FormEvent } from 'react';
import { LuSend } from 'react-icons/lu';
import { createNotification } from '../../services/notificationService';
import type {
  AudienceType, CourseOption, CreatableType, CreateNotificationInput, CurrentUser, SentNotification,
} from './types';

interface Props {
  user: CurrentUser;
  /** Teachers: only the courses they teach. Admins: every course. */
  courses: CourseOption[];
  onCreated: (n: SentNotification) => void;
}

const TITLE_MAX = 150;
const MESSAGE_MAX = 2000;

// Teachers can't message a whole role or everyone; the backend enforces this too.
const audienceOptions: Record<'teacher' | 'admin', { value: AudienceType; label: string }[]> = {
  teacher: [
    { value: 'CLASS', label: 'Students in one of my courses' },
  ],
  admin: [
    { value: 'ALL', label: 'Everyone' },
    { value: 'ROLE', label: 'Everyone with a role' },
    { value: 'CLASS', label: 'Students in a course' },
    { value: 'USER', label: 'A specific user' },
  ],
};

export default function CreateNotificationForm({ user, courses, onCreated }: Props) {
  const options = user.role === 'admin' ? audienceOptions.admin : audienceOptions.teacher;

  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [type, setType] = useState<CreatableType>('ANNOUNCEMENT');
  const [audience, setAudience] = useState<AudienceType>(options[0].value);
  const [courseId, setCourseId] = useState(courses[0]?.id ?? 0);
  const [userId, setUserId] = useState('');
  const [role, setRole] = useState('STUDENT');

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const validate = (): string | null => {
    if (!title.trim()) return 'Add a title.';
    if (!message.trim()) return 'Add a message.';
    if (audience === 'CLASS' && !courseId) return 'Choose a course.';
    if (audience === 'USER' && !/^\d+$/.test(userId.trim())) return 'Enter a valid user ID (numbers only).';
    return null;
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault(); // stop the browser from reloading the page
    setError(null);
    setSuccess(null);

    const problem = validate();
    if (problem) { setError(problem); return; }

    const input: CreateNotificationInput = {
      title: title.trim(),
      message: message.trim(),
      type,
      audienceType: audience,
      ...(audience === 'CLASS' && { targetClassId: courseId }),
      ...(audience === 'USER' && { targetUserId: Number(userId) }),
      ...(audience === 'ROLE' && { targetRole: role }),
    };

    setSubmitting(true);
    try {
      const created = await createNotification(user, input);
      onCreated(created);
      setSuccess(`Sent to ${created.recipientCount} ${created.recipientCount === 1 ? 'person' : 'people'}.`);
      setTitle('');
      setMessage('');
      setUserId('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Something went wrong.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form className="notif-form" onSubmit={handleSubmit} noValidate>
      <div className="form-row">
        <label className="field">
          <span className="field-label">Type</span>
          <select value={type} onChange={(e) => setType(e.target.value as CreatableType)}>
            <option value="ANNOUNCEMENT">Announcement</option>
            <option value="COURSE_UPDATE">Course update</option>
            <option value="REMINDER">Reminder</option>
          </select>
        </label>

        <label className="field">
          <span className="field-label">Send to</span>
          <select value={audience} onChange={(e) => setAudience(e.target.value as AudienceType)}>
            {options.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
        </label>

        {audience === 'CLASS' && (
          <label className="field">
            <span className="field-label">Course</span>
            <select value={courseId} onChange={(e) => setCourseId(Number(e.target.value))}>
              {courses.length === 0 && <option value={0}>No courses available</option>}
              {courses.map((c) => <option key={c.id} value={c.id}>{c.title}</option>)}
            </select>
          </label>
        )}

        {audience === 'USER' && (
          <label className="field">
            <span className="field-label">{user.role === 'admin' ? 'User ID' : 'Student ID'}</span>
            <input
              className="text-input"
              inputMode="numeric"
              placeholder="e.g. 42"
              value={userId}
              onChange={(e) => setUserId(e.target.value)}
            />
          </label>
        )}

        {audience === 'ROLE' && (
          <label className="field">
            <span className="field-label">Role</span>
            <select value={role} onChange={(e) => setRole(e.target.value)}>
              <option value="STUDENT">Students</option>
              <option value="TEACHER">Teachers</option>
              <option value="ADMIN">Admins</option>
            </select>
          </label>
        )}
      </div>

      <label className="field">
        <span className="field-label">
          Title <span className="counter">{title.length}/{TITLE_MAX}</span>
        </span>
        <input
          className="text-input"
          maxLength={TITLE_MAX}
          placeholder="e.g. Office hours moved to Thursday"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
        />
      </label>

      <label className="field">
        <span className="field-label">
          Message <span className="counter">{message.length}/{MESSAGE_MAX}</span>
        </span>
        <textarea
          className="text-input"
          rows={5}
          maxLength={MESSAGE_MAX}
          placeholder="Write the details here…"
          value={message}
          onChange={(e) => setMessage(e.target.value)}
        />
      </label>

      {error && <p className="form-msg form-error" role="alert">{error}</p>}
      {success && <p className="form-msg form-success" role="status">{success}</p>}

      <div className="form-actions">
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          <LuSend /> {submitting ? 'Sending…' : 'Send notification'}
        </button>
      </div>
    </form>
  );
}
