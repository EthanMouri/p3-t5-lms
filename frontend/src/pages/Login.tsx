import { useState } from "react";
import Input from "../components/Input";
import Button from "../components/Button";
import Logo from "../assets/LMS-2.png";
import { Link, useNavigate } from "react-router";
import { getCurrentUser, login } from "../api/authService";
import { useAuth } from "../hooks/useAuth";
import { isUser } from "../interfaces/User";

function Login() {
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');
    const navigate = useNavigate();
    const authContext = useAuth();

    function canSubmit(): boolean | undefined {
        if(!email.trim() || !password.trim()) {
            return false;
        }

        return true;
    }

    async function handleSubmit(e: React.FormEvent<HTMLFormElement>): Promise<void> {
        e.preventDefault();

        try {
            await login({ email, password });

            const user = await getCurrentUser();

            if (!isUser(user.data)) {
                throw new Error("The server returned an invalid user profile.");
            }

            authContext.setUser(user.data);
            navigate("/dashboard");

        } catch (error) {
            setError("Incorrect username or password. Please try again.");
            console.error("Login failed", error);
        }
    }

    return (
        <div className="h-screen w-full flex justify-center items-center">
            <div className="hidden md:flex flex-col justify-center w-full md:w-1/2 bg-linear-to-br from-[#00A6FB] to-[#003554] h-screen px-15 py-10 text-white text-center shadow-[0_10px_30px_rgba(5,25,35,0.15)]">
                <h1 className="text-4xl font-semibold hidden lg:block">Welcome!</h1>
                <img src={Logo} alt="logo" className="w-32 h-32 object-contain mx-auto" />
                <p className="text-gray-100">We're glad to have you back. Sign in to access your classes, track your progress, and continue your learning journey.</p>
                <p className="text-gray-100 my-5">Learn more about LMS <a className="underline" href="https://github.com/ttbr225/p2-t5-lms">Here</a></p>
            </div>
            <form onSubmit={handleSubmit} className="flex flex-col justify-center gap-3 w-full md:w-1/2 px-10 h-screen bg-white shadow-[0_10px_30px_rgba(5,25,35,0.15)]">
                <div className="flex flex-col gap-y-2">
                    <h1 className="text-4xl font-semibold text-[#051923] text-center">Login</h1>
                    <p className="text-[#003554] text-center">Enter your credentials below.</p>
                </div>
                <div className="flex flex-col gap-y-4">
                    <Input label="Email" value={email} onChange={setEmail} type="email" />
                    <Input label="Password" value={password} onChange={setPassword} type="password" />
                    <p className="text-sm text-center mb-5 text-[#003554]">Don't have an account? <Link className="text-blue-600 underline" to="/Register">Register</Link></p>
                    <p className="text-xs text-red-500">{error}</p>
                    <Button label="Login" type="submit" disabled={!canSubmit()} className="text-white border-2 bg-[#006494] rounded-xl py-2 p-3 enabled:hover:bg-white enabled:hover:text-[#00A6FB] enabled:hover:border-2 enabled:hover:cursor-pointer disabled:bg-gray-500 disabled:hover:cursor-not-allowed" />
                </div>
            </form>
        </div>
    )
}

export default Login;