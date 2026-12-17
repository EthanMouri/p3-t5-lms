/** @file Describes a named module and its ordered published content links. */
import type { PublishedModuleItem } from "./PublishedModuleItem";
/** Position is the zero-based saved order; id remains unchanged when reordered. */
export interface PublishedCourseModule {
  id: string;
  name: string;
  position: number;
  items: PublishedModuleItem[];
}
