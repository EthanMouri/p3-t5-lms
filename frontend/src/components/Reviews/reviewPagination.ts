const MAX_VISIBLE_PAGE_NUMBERS = 7;

export function getVisiblePageNumbers(
    page: number,
    totalPages: number
): number[] {
    if (totalPages <= MAX_VISIBLE_PAGE_NUMBERS) {
        return Array.from({ length: totalPages }, (_, index) => index + 1);
    }

    if (page <= 4) {
        return [1, 2, 3, 4, 5, 6, totalPages];
    }

    if (page >= totalPages - 3) {
        return [
            1,
            ...Array.from({ length: 6 }, (_, index) => totalPages - 5 + index),
        ];
    }

    return [1, page - 2, page - 1, page, page + 1, page + 2, totalPages];
}
