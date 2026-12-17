import { useEffect, useState } from 'react';
import { LuArrowLeft } from 'react-icons/lu';
import { Link } from 'react-router';
import NotificationCenter from '../components/notifications/NotificationCenter';
import type { CourseOption } from '../components/notifications/types';
import { useAuth } from '../hooks/useAuth';
import { getCourseCatalog, getTeachingCourses } from '../services/courseService';
import '../styles/dashboard-theme.css';
import type { Role } from '../types';

export default function NotifcationsPage(){
    const {user} = useAuth();
    const [courses, setCourses] = useState<CourseOption[]>([]);
    const [courseError, setCourseError] = useState('');
    const role = (user?.role.toLowerCase() ?? 'student') as Role;
    const me = {id: user?.userId ?? 0, role}

    useEffect(() => {
        if(role === 'student') return;
        const coursesRequest = role === 'teacher' ? getTeachingCourses() : getCourseCatalog();
        coursesRequest
            .then((list) => setCourses(list.map((c) => ({id: c.id, title: c.title}))))
            .catch((failure: Error) => setCourseError(failure.message));
    }, [role]);

    return(
        <div className = "dashboard-app">
            <div className = "main">
                <main className = "content">
                    <Link to = {`/dashboard`} className = "back-link">
                        <LuArrowLeft /> Back to dashboard
                    </Link>
                    <NotificationCenter user = {me} courses = {courses} />
                    {courseError && <p role="alert">{courseError}</p>}
                </main>
            </div>
        </div>
    );
}