import api from "./axios";
import type { Curriculum, NewCurriculum } from "../features/curriculum/curriculum";

export class CurriculumAPIService {
    async getCurricula(): Promise<Curriculum[]> {
        const response = await api.get<Curriculum[]>("curricula");
        return response.data;
    }

    async createCurriculum(input: NewCurriculum): Promise<Curriculum> {
        const response = await api.post<Curriculum>("curricula", input);
        return response.data;
    }
}

export const curriculumAPIService = new CurriculumAPIService();
