// Confirm all initial data was inserted before creating the service account.
(() => {
    const contentDatabase = db.getSiblingDB("content_db");
    const expectedCounts = {
    "course_modules": 283,
    "module_items": 1990,
    "lesson_completion": 2954,
    "course_references": 25,
    "lessons_mongo": 1427
};
    for (const [collectionName, expected] of Object.entries(expectedCounts)) {
        const actual = contentDatabase.getCollection(collectionName).countDocuments({});
        if (actual !== expected) {
            throw new Error(collectionName + ": expected " + expected + ", found " + actual);
        }
        print(collectionName + ": " + actual + " documents verified.");
    }
})();
