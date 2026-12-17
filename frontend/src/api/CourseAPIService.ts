import api from "./axios";
import type { Course } from "../types";

export interface CourseApiResponse extends Omit<Course, "startDate" | "endDate"> {
    startDate: string;
    endDate: string;
}

export interface CreateClassInput {
    title: string;
    description: string;
    category: string;
    lessonCount: number;
    durationHours: number;
    startDate: string;
    endDate: string;
}

export class CourseAPIService {
    async getEnrolledCourses(): Promise<CourseApiResponse[]> {
        const response = await api.get<CourseApiResponse[]>("classes/enrolled");
        return response.data;
    }

    async getTeachingCourses(): Promise<CourseApiResponse[]> {
        const response = await api.get<CourseApiResponse[]>("classes/teaching");
        return response.data;
    }

    async getCourseCatalog(): Promise<CourseApiResponse[]> {
        const response = await api.get<CourseApiResponse[]>("courses");
        return response.data;
    }

    async createClass(input: CreateClassInput): Promise<CourseApiResponse> {
        const response = await api.post<CourseApiResponse>("classes", input);
        return response.data;
    }
}

export const courseAPIService = new CourseAPIService();
