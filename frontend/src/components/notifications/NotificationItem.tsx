import { timeAgo, typeMeta } from "./notificationUtils";
import type { AppNotification } from "./types";

interface Props{
    notification: AppNotification;
    onClick: (n: AppNotification) => void;
    compact?: boolean;
}

export default function NotificationItem({notification: n, onClick, compact = false}: Props){
    const {icon: Icon, color, bg, label} = typeMeta[n.type];

    return(
        <button
            className = {`notif-item ${n.read ? '' : 'is-unread'} ${compact ? 'is-compact' : ''}`}
            onClick = {() => onClick(n)}
        >
            <span className = "notif-icon" style = {{color, background: bg}} title = {label}>
                <Icon />
            </span>
            <span className = "notif-body">
                <span className = "notif-title">{n.title}</span>
                <span className = "notif-message">{n.message}</span>
                <span className = "notif-time">{timeAgo(n.createdAt)}</span>
            </span>
            {!n.read && <span className = "notif-dot" aria-label = "Unread" />}
        </button>
    );
}