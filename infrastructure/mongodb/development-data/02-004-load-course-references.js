// Development seed data: bounded-size part of the original Project 2 dataset.
(() => {
    const contentDatabase = db.getSiblingDB("content_db");
    const utcDay = new Date();
    utcDay.setUTCHours(0, 0, 0, 0);
    function dateDaysAgo(days, hour = 12, minute = 0) {
        const date = new Date(utcDay.getTime() - days * 86400000);
        date.setUTCHours(hour, minute, 0, 0);
        return date;
    }
    const documents = [
{"_id": NumberInt(1), "class_id": NumberInt(1), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(2), "class_id": NumberInt(2), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(3), "class_id": NumberInt(3), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(4), "class_id": NumberInt(4), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(5), "class_id": NumberInt(5), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(6), "class_id": NumberInt(6), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(7), "class_id": NumberInt(7), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(8), "class_id": NumberInt(8), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(9), "class_id": NumberInt(9), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(10), "class_id": NumberInt(10), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(11), "class_id": NumberInt(11), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(12), "class_id": NumberInt(12), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(13), "class_id": NumberInt(13), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(14), "class_id": NumberInt(14), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(15), "class_id": NumberInt(15), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(16), "class_id": NumberInt(16), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(17), "class_id": NumberInt(17), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(18), "class_id": NumberInt(18), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(19), "class_id": NumberInt(19), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(20), "class_id": NumberInt(20), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(21), "class_id": NumberInt(21), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(22), "class_id": NumberInt(22), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(23), "class_id": NumberInt(23), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(24), "class_id": NumberInt(24), "course_status": "PUBLISHED", "synced_at": new Date()},
{"_id": NumberInt(25), "class_id": NumberInt(25), "course_status": "PUBLISHED", "synced_at": new Date()}
    ];
    const collection = contentDatabase.getCollection("course_references");
    for (let index = 0; index < documents.length; index += 100) {
        collection.insertMany(documents.slice(index, index + 100), {ordered: true});
    }
    print("course_references: part 1, " + documents.length + " documents installed.");
})();
