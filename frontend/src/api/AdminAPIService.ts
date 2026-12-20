import api from "./axios";
import type { User } from "../interfaces/User";

export interface AdminDashboard {
  metrics: {
    totalUsers: number;
    students: number;
    teachers: number;
    admins: number;
    classes: number;
    enrollments: number;
    assessments: number | null;
    reviews: number;
    notifications: number;
    httpRequestsSinceStartup: number;
  };
  trafficEndpoints: {
    method: string;
    route: string;
    requestCount: number;
  }[];
  auditEvents: {
    occurredAt: string;
    recordType: string;
    recordId: string;
    action: string;
    actorId: number | null;
    actorName: string | null;
    summary: string;
  }[];
}

export interface CreateAdminInput {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
}

class AdminAPIService {
  async getDashboard(): Promise<AdminDashboard> {
    const response = await api.get<AdminDashboard>("admin/dashboard");
    return response.data;
  }

  async createAdmin(input: CreateAdminInput): Promise<User> {
    const response = await api.post<User>("admin/admins", input);
    return response.data;
  }
}

export const adminAPIService = new AdminAPIService();
