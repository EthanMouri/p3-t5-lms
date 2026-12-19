import { useEffect, useMemo, useState } from 'react';
import { LuCheckCheck, LuTrash2 } from 'react-icons/lu';
import {
  deleteNotification, getInbox, getSent, markAllRead, markRead,
} from '../../services/notificationService';
import '../dashboards/Home.css';
import CreateNotificationForm from './CreateNotificationForm';
import NotificationItem from './NotificationItem';
import './notifications.css';
import { timeAgo, typeMeta } from './notificationUtils';
import type {
  AppNotification, CourseOption, CurrentUser, NotificationType, SentNotification,
} from './types';

type Tab = 'inbox' | 'sent' | 'create';

interface Props {
  user: CurrentUser;
  courses?: CourseOption[];
}

export default function NotificationCenter({ user, courses = [] }: Props) {
  // Only the role is needed here; the backend identifies the user from the JWT.
  const canSend = user.role === 'teacher' || user.role === 'admin';
  const [tab, setTab] = useState<Tab>('inbox');

  // Inbox state
  const [inbox, setInbox] = useState<AppNotification[]>([]);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [typeFilter, setTypeFilter] = useState<NotificationType | 'ALL'>('ALL');
  const [expandedId, setExpandedId] = useState<number | null>(null);

  // Sent state
  const [sent, setSent] = useState<SentNotification[]>([]);
  const [confirmDeleteId, setConfirmDeleteId] = useState<number | null>(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([getInbox(), canSend ? getSent() : Promise.resolve([])])
      .then(([inboxData, sentData]) => {
        setInbox(inboxData);
        setSent(sentData);
      })
      .catch((e: Error) => setError(e.message))
      .finally(() => setLoading(false));
  }, [canSend]);

  const unreadCount = inbox.filter((n) => !n.read).length;

  const visibleInbox = useMemo(
    () => inbox.filter((n) =>
      (!unreadOnly || !n.read) && (typeFilter === 'ALL' || n.type === typeFilter)),
    [inbox, unreadOnly, typeFilter],
  );

  const openNotification = (n: AppNotification) => {
    setExpandedId((current) => (current === n.id ? null : n.id));
    if (!n.read) {
      setInbox((prev) => prev.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
      markRead(n.id).catch(() => { /* it will show as unread again on the next load */ });
    }
  };

  const handleMarkAll = () => {
    setInbox((prev) => prev.map((n) => ({ ...n, read: true })));
    markAllRead().catch(() => { /* ignore */ });
  };

  const handleDelete = async (id: number) => {
    setConfirmDeleteId(null);
    try {
      await deleteNotification(id);
      setSent((prev) => prev.filter((n) => n.id !== id));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not delete.');
    }
  };

  const audienceLabel = (n: SentNotification) => {
    switch (n.audienceType) {
      case 'ALL': return 'Everyone';
      case 'ROLE': return `All ${n.targetRole?.toLowerCase()}s`;
      case 'CLASS': return courses.find((c) => c.id === n.targetClassId)?.title ?? `Course #${n.targetClassId}`;
      case 'USER': return `User #${n.targetUserId}`;
    }
  };

  const tabs: { key: Tab; label: string; count?: number }[] = [
    { key: 'inbox', label: 'Inbox', count: unreadCount },
    ...(canSend ? [
      { key: 'sent' as const, label: 'Sent', count: sent.length },
      { key: 'create' as const, label: 'New notification' },
    ] : []),
  ];

  return (
    <section>
      <div className="page-header">
        <div>
          <h1 className="page-title">Notifications</h1>
          <p className="page-subtitle">
            {canSend
              ? 'Read your notifications and send updates to your learners'
              : 'Scores, announcements and reminders from your courses'}
          </p>
        </div>
      </div>

      <div className="toolbar">
        <div className="status-tabs" role="tablist">
          {tabs.map((t) => (
            <button
              key={t.key}
              role="tab"
              aria-selected={tab === t.key}
              className={`status-tab ${tab === t.key ? 'is-active' : ''}`}
              onClick={() => setTab(t.key)}
            >
              {t.label}
              {t.count !== undefined && t.count > 0 && <span className="tab-count">{t.count}</span>}
            </button>
          ))}
        </div>

        {tab === 'inbox' && (
          <div className="filters">
            <select
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value as NotificationType | 'ALL')}
              aria-label="Type"
            >
              <option value="ALL">All types</option>
              {Object.entries(typeMeta).map(([value, meta]) => (
                <option key={value} value={value}>{meta.label}</option>
              ))}
            </select>
            <label className="checkbox">
              <input
                type="checkbox"
                checked={unreadOnly}
                onChange={(e) => setUnreadOnly(e.target.checked)}
              />
              Unread only
            </label>
            <button className="btn btn-ghost" onClick={handleMarkAll} disabled={unreadCount === 0}>
              <LuCheckCheck /> Mark all as read
            </button>
          </div>
        )}
      </div>

      {error && <p className="state state-error">{error}</p>}
      {loading && <p className="state">Loading notifications…</p>}

      {!loading && tab === 'inbox' && (
        <div className="notif-panel">
          {visibleInbox.length === 0 && (
            <p className="notif-empty">{unreadOnly ? 'No unread notifications.' : 'No notifications yet.'}</p>
          )}
          {visibleInbox.map((n) => (
            <div key={n.id} className={expandedId === n.id ? 'is-expanded' : ''}>
              <NotificationItem notification={n} onClick={openNotification} />
            </div>
          ))}
        </div>
      )}

      {!loading && tab === 'sent' && (
        <div className="notif-panel">
          {sent.length === 0 && <p className="notif-empty">You haven't sent any notifications yet.</p>}
          {sent.map((n) => {
            const { icon: Icon, color, bg } = typeMeta[n.type];
            const pct = n.recipientCount ? Math.round((n.readCount / n.recipientCount) * 100) : 0;
            return (
              <div key={n.id} className="sent-item">
                <span className="notif-icon" style={{ color, background: bg }}><Icon /></span>
                <div className="notif-body">
                  <span className="notif-title">{n.title}</span>
                  <span className="notif-message">{n.message}</span>
                  <span className="notif-time">
                    To {audienceLabel(n)} · {timeAgo(n.createdAt)}
                  </span>
                </div>
                <div className="sent-stats" title={`${n.readCount} of ${n.recipientCount} have read this`}>
                  <span className="sent-pct">{pct}% read</span>
                  <span className="sent-bar"><span style={{ width: `${pct}%` }} /></span>
                  <span className="sent-count">{n.readCount}/{n.recipientCount}</span>
                </div>
                {confirmDeleteId === n.id ? (
                  <div className="confirm">
                    <span>Delete?</span>
                    <button className="btn btn-danger" onClick={() => handleDelete(n.id)}>Delete</button>
                    <button className="btn btn-ghost" onClick={() => setConfirmDeleteId(null)}>Cancel</button>
                  </div>
                ) : (
                  <button
                    className="icon-btn"
                    onClick={() => setConfirmDeleteId(n.id)}
                    aria-label="Delete notification"
                  >
                    <LuTrash2 />
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}

      {tab === 'create' && canSend && (
        <div className="notif-panel notif-panel-padded">
          <CreateNotificationForm
            user={user}
            courses={courses}
            onCreated={(n: SentNotification) => setSent((prev) => [n, ...prev])}
          />
        </div>
      )}
    </section>
  );
}