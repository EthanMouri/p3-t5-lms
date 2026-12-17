import { describe, expect, it } from "vitest";
import { getVisiblePageNumbers } from "./reviewPagination";

describe("review pagination page numbers", () => {
    it("shows all pages when there are at most seven", () => {
        expect(getVisiblePageNumbers(3, 7)).toEqual([1, 2, 3, 4, 5, 6, 7]);
    });

    it("shows the first six pages and the last page near the beginning", () => {
        expect(getVisiblePageNumbers(4, 12)).toEqual([1, 2, 3, 4, 5, 6, 12]);
    });

    it("centers five nearby pages between the first and last pages", () => {
        expect(getVisiblePageNumbers(7, 12)).toEqual([1, 5, 6, 7, 8, 9, 12]);
    });

    it("shows the first page and the last six pages near the end", () => {
        expect(getVisiblePageNumbers(9, 12)).toEqual([1, 7, 8, 9, 10, 11, 12]);
    });

    it("never shows more than seven numbered pages", () => {
        expect(getVisiblePageNumbers(50, 100)).toHaveLength(7);
    });
});
