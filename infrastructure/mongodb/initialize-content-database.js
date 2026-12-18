const contentDatabase = db.getSiblingDB("content_db");

const contentServicePassword =
    process.env.MONGODB_CONTENT_SERVICE_PASSWORD;

if (!contentServicePassword) {
    throw new Error("Missing MongoDB content service password.");
}

// Create the initial learning content collections.
contentDatabase.createCollection("course_modules");
contentDatabase.createCollection("module_items");
contentDatabase.createCollection("lesson_completion");
contentDatabase.createCollection("lessons_mongo");

// Create the learning content service account.
contentDatabase.createUser({
    user: "content_service",
    pwd: contentServicePassword,
    roles: [
        {
            role: "readWrite",
            db: "content_db"
        }
    ]
});

print("Learning content database has been initialized.");