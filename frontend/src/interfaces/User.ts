
export interface User {
    userId: number,
    firstName: string,
    lastName: string,
    email: string,
    role: "STUDENT" | "TEACHER" | "ADMIN"
}

export function isUser(value: unknown): value is User {
    return typeof value === "object"
        && value !== null
        && "userId" in value
        && typeof value.userId === "number"
        && "email" in value
        && typeof value.email === "string"
        && "firstName" in value
        && typeof value.firstName === "string"
        && "lastName" in value
        && typeof value.lastName === "string"
        && "role" in value
        && (value.role === "STUDENT" || value.role === "TEACHER" || value.role === "ADMIN");
}