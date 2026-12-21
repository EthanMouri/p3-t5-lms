/** A module header and its ordered content references. */
package com.rev.lms.enrollmentassessment.dto.response;
import java.util.List;
/** Module names are display text; id remains independent of that name. */
public record ModuleSummary(String id, String name, int position, List<ModuleItemSummary> items) {}
