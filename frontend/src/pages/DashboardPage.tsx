import { NavLink, Outlet, useNavigate } from 'react-router';
import { useAuth } from '../hooks/useAuth';
import { logout } from '../api/authService';
import Button from '../components/Button';
import '../styles/dashboard-theme.css';

export default function DashboardPage() {
    const { user, setUser } = useAuth();
    const navigate = useNavigate();

    async function handleLogout() {
        try {
            await logout();
            setUser(null);
            navigate('/login');
        } catch (error) {
            console.error('Logout failed', error);
        }
    }

    return (
        <div className="dashboard-app">
            <div className="main">
                <main className="content">
                    <nav className="m4-nav flex items-center" aria-label="Dashboard">
                        <NavLink to="." end>Home</NavLink>
                        {user?.role === 'STUDENT' && (
                            <NavLink to="/dashboard/classes">Classes</NavLink>
                        )}
                        {(user?.role === 'STUDENT' || user?.role === 'TEACHER') && (
                            <NavLink to="/dashboard/todo">Todo List</NavLink>
                        )}

                        <div className="ml-auto">
                            <Button
                                label="Logout"
                                type="button"
                                onClick={handleLogout}
                                className="border! text-center! bg-[#00A6FB]! text-white! text-sm! rounded-lg py-1! px-3! hover:cursor-pointer hover:bg-[#0582ca]!"
                            />
                        </div>
                    </nav>

                    <Outlet />
                </main>
            </div>
        </div>
    );
}
