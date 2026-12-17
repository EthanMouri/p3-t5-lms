import { useState, useEffect } from "react";
import { AuthContext } from "./interfaces/AuthContextType";
import { isUser, type User } from "./interfaces/User";
import { getCurrentUser } from "./api/authService";

interface AuthProviderProps {
    children: React.ReactNode;
}

function AuthProvider({ children }: AuthProviderProps) {
    const [user, setUser] = useState<User | null>(null);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        async function checkAuth() {
            try {
                const response = await getCurrentUser();
                setUser(isUser(response.data) ? response.data : null);
            } catch {
                setUser(null);
            } finally {
                setLoading(false);
            }
        }

        checkAuth();
    }, []);

    return (
        <AuthContext.Provider value={{ user, setUser, loading }}>
            {children}
        </AuthContext.Provider>
    );
}

export default AuthProvider;