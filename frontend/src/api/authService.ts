import type { RegisterForm } from "../interfaces/Auth";
import type { User } from "../interfaces/User"; 
import api from "./axios"

export const register = async (data: RegisterForm) => {
    const response = await api.post("/auth/register", data);
    return response.data;
};

export const login = async (data: Pick<User, "email"> & { password: string }) => {
    return api.post("/auth/login", data);
};

export const getCurrentUser = async () => {
    return api.get<unknown>("/auth/me");
}

export const logout = async () => {
    return api.post("/auth/logout");
}