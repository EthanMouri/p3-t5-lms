/** @file Converts failed content requests into readable messages. */
import { isAxiosError } from "axios";

/** Gives useful next steps without showing database errors or credentials. */
export function getLearningContentErrorMessage(error: unknown, action: "load" | "save" = "load"): string {
  if (isAxiosError(error)) {
    const body: unknown = error.response?.data;
    if (error.response && error.response.status >= 400 && error.response.status < 500 &&
        typeof body === "object" && body !== null && "message" in body && typeof body.message === "string")
      return body.message;
    if (error.response?.status === 401)
      return "Your session has expired. Refresh the page to sign in again.";
    if (error.response?.status === 403)
      return "You do not have access to this course. Refresh the page if your session has expired.";
    if (error.response?.status === 409)
      return "This lesson changed since you opened it. Reload before saving so newer work is not overwritten.";
    if (error.response?.status === 400)
      return "Some lesson content is invalid. Check the lesson fields and try again.";
    if (error.response?.status === 404)
      return "The requested course or published lesson could not be found.";
    if (error.response?.status === 503)
      return "Lesson content is temporarily unavailable. Please try again shortly.";
  }
  return action === "save" ? "Could not save this lesson. Please try again." : "Could not load this content. Please try again.";
}
