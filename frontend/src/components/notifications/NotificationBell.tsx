import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { LuBell, LuCheckCheck } from 'react-icons/lu';
import { getInbox, getUnreadCount, markAllRead, markRead } from '../../services/notificationService';
import NotificationItem from './NotificationItem';
import './notifications.css';
import type { AppNotification, CurrentUser } from './types';

interface Props {
  user: CurrentUser;
  /** Called when the user clicks "View all" (e.g. navigate to the notifications page). */
  onViewAll: () => void;
}

const POLL_MS = 30_000; // check for new notifications every 30 seconds

export default function NotificationBell({ user, onViewAll }: Props) {
  // Parents often write user={{ id, role }}, which is a NEW object every render.
  // Depending on that object directly would restart polling on every render,
  // so rebuild it only when the id or role actually changes.
  const { id, role } = user;
  const me = useMemo(() => ({ id, role }), [id, role]);

  const [open, setOpen] = useState(false);
  const [unread, setUnread] = useState(0);
  const [items, setItems] = useState<AppNotification[]>([]);
  const [loading, setLoading] = useState(false);
  const wrapperRef = useRef<HTMLDivElement>(null);

  const refreshCount = useCallback(() => {
    getUnreadCount(me).then(setUnread).catch(() => { /* keep the last count */ });
  }, [me]);

  // Poll the unread count for the badge
  useEffect(() => {
    refreshCount();
    const timer = setInterval(refreshCount, POLL_MS);
    return () => clearInterval(timer); // stop polling when the component unmounts
  }, [refreshCount]);

  // Open/close the dropdown, loading the latest items each time it opens
  const toggle = () => {
    if (open) {
      setOpen(false);
      return;
    }
    setOpen(true);
    setLoading(true);
    getInbox(me)
      .then((list) => setItems(list.slice(0, 6)))
      .catch(() => { /* keep whatever was shown last */ })
      .finally(() => setLoading(false));
  };

  // Close when clicking outside or pressing Escape
  useEffect(() => {
    if (!open) return;
    const onClick = (e: MouseEvent) => {
      if (!wrapperRef.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false);
    document.addEventListener('mousedown', onClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onClick);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  const handleItemClick = async (n: AppNotification) => {
    if (n.read) return;
    // Update the screen right away, then tell the server
    setItems((prev) => prev.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
    setUnread((c) => Math.max(0, c - 1));
    await markRead(me, n.id).catch(refreshCount);
  };

  const handleMarkAll = async () => {
    setItems((prev) => prev.map((x) => ({ ...x, read: true })));
    setUnread(0);
    await markAllRead(me).catch(refreshCount);
  };

  return (
    <div className="notif-bell" ref={wrapperRef}>
      <button
        className="icon-btn"
        onClick={toggle}
        aria-label={`Notifications${unread ? ` (${unread} unread)` : ''}`}
        aria-expanded={open}
      >
        <LuBell />
        {unread > 0 && <span className="notif-badge">{unread > 9 ? '9+' : unread}</span>}
      </button>

      {open && (
        <div className="notif-dropdown" role="dialog" aria-label="Notifications">
          <div className="notif-dropdown-header">
            <strong>Notifications</strong>
            {unread > 0 && (
              <button className="link-btn" onClick={handleMarkAll}>
                <LuCheckCheck /> Mark all as read
              </button>
            )}
          </div>

          <div className="notif-dropdown-list">
            {loading && items.length === 0 && <p className="notif-empty">Loading…</p>}
            {!loading && items.length === 0 && <p className="notif-empty">You're all caught up.</p>}
            {items.map((n) => (
              <NotificationItem key={n.id} notification={n} onClick={handleItemClick} compact />
            ))}
          </div>

          <button className="notif-view-all" onClick={() => { setOpen(false); onViewAll(); }}>
            View all notifications
          </button>
        </div>
      )}
    </div>
  );
}
