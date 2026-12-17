/** @file Sends authorized course organization changes to Spring. */
import api from "./axios";
/** Creates an empty module with a server-generated UUID. */
export async function createModule(courseId: number, name: string) {
  await api.post(`/v1/module3/courses/${courseId}/modules`, { name });
}
/** Renames display text without changing identity. */
export async function renameModule(courseId: number, moduleId: string, name: string) {
  await api.put(`/v1/module3/courses/${courseId}/modules/${moduleId}`, { name });
}
/** Deletes only an empty module; the server checks SQL and Mongo content. */
export async function deleteModule(courseId: number, moduleId: string) {
  await api.delete(`/v1/module3/courses/${courseId}/modules/${moduleId}`);
}
/** Saves a complete permutation of the course's module UUIDs. */
export async function reorderModules(courseId: number, ids: string[]) {
  await api.put(`/v1/module3/courses/${courseId}/modules/order`, { ids });
}
/** Saves the complete mixed-content order inside a module. */
export async function reorderItems(courseId: number, moduleId: string, ids: string[]) {
  await api.put(`/v1/module3/courses/${courseId}/modules/${moduleId}/items/order`, { ids });
}
/** Moves one lesson reference without changing its identity or publishing its draft. */
export async function moveLesson(courseId: number, lessonId: string, sourceModuleId: string, targetModuleId: string, targetIndex?: number) {
  await api.put(`/v1/module3/courses/${courseId}/lessons/${lessonId}/location`,
    { sourceModuleId, targetModuleId, ...(targetIndex !== undefined ? { targetIndex } : {}) });
}
/** Removes a lesson from the course and archives its stored document for recovery. */
export async function deleteLesson(courseId: number, lessonId: string) {
  await api.delete(`/v1/module3/courses/${courseId}/lessons/${lessonId}`);
}
