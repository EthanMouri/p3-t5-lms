export interface RegisterForm {
    firstName: string;
    lastName: string;
    email: string;
    role: "student" | "teacher" | "admin";
    password: string;
}

export interface RegisterErrors {
    firstName?: string;
    lastName?: string;
    email?: string;
    role?: string;
    password?: string;
    verifyPassword?: string;
    server?: string;
}