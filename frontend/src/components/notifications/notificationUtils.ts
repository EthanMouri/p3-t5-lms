import type { IconType } from 'react-icons';
import { LuAlarmClock, LuAward, LuBookOpen, LuGraduationCap, LuMegaphone } from 'react-icons/lu';
import type { NotificationType } from './types';

export const typeMeta: Record<NotificationType, {label: string; icon: IconType; color: string; bg: string}> = {
    ASSESSMENT_SCORE: {label: 'Grade', icon: LuAward, color: '#15803d', bg: '#dcfce7'},
    ENROLLMENT: { label: 'Enrollment', icon: LuGraduationCap, color: '#7c3aed', bg: '#ede9fe' },
    ANNOUNCEMENT: { label: 'Announcement', icon: LuMegaphone, color: 'var(--primary)', bg: 'color-mix(in srgb, var(--primary) 14%, white)' },
    COURSE_UPDATE: { label: 'Course update', icon: LuBookOpen, color: '#0369a1', bg: '#e0f2fe' },
    REMINDER: { label: 'Reminder', icon: LuAlarmClock, color: '#b45309', bg: '#fef3c7' },
};

export function timeAgo(date: Date): string{
    const minutes = Math.floor((Date.now() - date.getTime()) / 60_000);
    if (minutes < 1) return 'just now';
    if (minutes < 60) return `${minutes}m ago`;
    const hours = Math.floor(minutes / 60);
    if (hours < 24) return `${hours}h ago`;
    const days = Math.floor(hours / 24);
    if (days < 7) return `${days}d ago`;
    return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });    
}