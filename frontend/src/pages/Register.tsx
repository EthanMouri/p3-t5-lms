
import { useState } from "react";
import Input from "../components/Input";
import Button from "../components/Button";
import Logo from "../assets/LMS-2.png";
import { Link } from "react-router";
import RadioButton from "../components/RadioButton";
import type { RegisterForm, RegisterErrors } from "../interfaces/Auth";
import { register } from "../api/authService";
import { useNavigate } from "react-router";

function Register() {
    const [email, setEmail] = useState('');
    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [password, setPassword] = useState('');
    const [verifyPassword, setVerifyPassword] = useState('');
    const [role, setRole] = useState('');
    
    const question = "Which best describes you?";
    const choices = ["Student", "Teacher"];
    const [errors, setErrors] = useState<Partial<RegisterErrors>>({});

    const navigate = useNavigate();

    async function handleSubmit(e: React.SubmitEvent<HTMLFormElement>): Promise<void> {
        e.preventDefault();
        
        const validateErrors = validateForm();
        setErrors(validateErrors);
        if (Object.keys(validateErrors).length > 0) {
            return;
        }

        const user = {
            email: email,
            firstName: firstName,
            lastName: lastName,
            role: role.toUpperCase(),
            password: password,
        } as RegisterForm;

        try {
            await register(user);
            navigate("/login");
        } catch (e) {
            console.error("Registration failed", e);
            setErrors((previous) => ({
                ...previous,
                server: "Registration failed. Check your details and try again.",
            }));
        }

    }

    function canSubmit(): boolean | undefined {
        if(!email.trim() || !firstName.trim() || !lastName.trim() || !password.trim() || !verifyPassword.trim() || !role) {
            return false;
        }
        return true;
    }

    const validateForm = (): Partial<Record<keyof RegisterErrors, string>> => {
        const errors: Partial<Record<keyof RegisterErrors, string>> = {};

        if (!firstName.trim()) {
            errors.firstName = "First name is required";
        }

        if (!lastName.trim()) {
            errors.lastName = "Last name is required";
        }
        if (!email.trim()) {
            errors.email = "Email is required";
        } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            errors.email = "Invalid email address";
        }
        if (password.length < 8) {
            errors.password = "Password must be at least 8 characters";
        } else if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?.]).+$/.test(password)) {
            errors.password = "Password must include uppercase and lowercase letters, a number, and a special character (@$!%*?.)";
        }

        if (password !== verifyPassword) {
            errors.verifyPassword = "Passwords do not match";
        }

        if (!role) {
            errors.role = "You must choose a role";
        }

        return errors;
    }

    return (
        <div className="min-h-screen w-full flex justify-center items-center py-8">
            <div className="hidden md:flex flex-col justify-center w-1/2 lg:w-1/4 bg-linear-to-br from-[#00A6FB] to-[#003554] h-190 px-15 py-10 rounded-l-2xl text-white text-center shadow-[0_10px_30px_rgba(5,25,35,0.15)]">
                <h1 className="text-4xl font-semibold hidden lg:block">Join Us!</h1>
                <img src={Logo} alt="logo" className="w-32 h-32 object-contain mx-auto" />
                <p className="text-gray-100">
                    Create your account to access your classes, track your progress, and begin your learning journey.
                </p>
                <p className="text-gray-100 my-5">
                    Learn more about LMS <a className="underline" href="https://github.com/ttbr225/p2-t5-lms">Here</a>
                </p>
            </div>
            <form onSubmit={handleSubmit} className="flex flex-col justify-center gap-3 w-full md:w-1/2 lg:w-1/4 h-190 px-10 py-10 rounded-2xl md:rounded-l-none bg-white shadow-[0_10px_30px_rgba(5,25,35,0.15)]">
                <div className="flex flex-col gap-y-2">
                    <h1 className="text-4xl font-semibold text-[#051923] text-center">Register</h1>
                    <p className="text-[#003554] text-center">Enter your credentials below.</p>
                </div>
                <div className="flex flex-col gap-y-4">
                    <Input label="Email" value={email} type="text" onChange={setEmail} error={errors.email} />
                    <Input label="First Name" value={firstName} type="text" onChange={setFirstName} error={errors.firstName} />
                    <Input label="Last Name" value={lastName} type="text" onChange={setLastName} error={errors.lastName} />
                    <Input label="Password" value={password} type="password" onChange={setPassword} error={errors.password} />
                    <Input label="Verify Password" value={verifyPassword} type="password" onChange={setVerifyPassword} error={errors.verifyPassword} />
                    <RadioButton choices={choices} question={question} error={errors.role} value={role} onChange={setRole} />
                    <p className="text-sm text-center text-[#003554]">
                        Already have an account? <Link className="text-blue-600 underline" to="/Login">Login</Link>
                    </p>
                    <p className="text-xs text-red-500" role="alert">{errors.server}</p>
                    <Button label="Register" type="submit" disabled={!canSubmit()} className="text-white border-2 bg-[#006494] rounded-xl py-2 p-3 enabled:hover:bg-white enabled:hover:text-[#00A6FB] enabled:hover:border-2 enabled:hover:cursor-pointer disabled:bg-gray-500 disabled:hover:cursor-not-allowed" />
                </div>
            </form>
        </div>
    );
}

export default Register;
