/** Minimal permission-checked context for creating a lesson in one module. */
package com.rev.lms_backend.dto.response;
/** Avoids loading every module and lesson title just to open an editor. */
public record ModuleEditorContext(int courseId, String moduleId, String moduleName) {}
