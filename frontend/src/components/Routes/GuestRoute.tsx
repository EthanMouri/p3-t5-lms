import { Navigate, Outlet } from "react-router";
import { useAuth } from "../../hooks/useAuth";

function GuestRoute() {
    const { user, loading } = useAuth();

    if (loading) {
        return <p>Loading...</p>;
    }

    if (user) {
        return <Navigate to="/dashboard" replace />;
    }

    return <Outlet />;
}

export default GuestRoute;