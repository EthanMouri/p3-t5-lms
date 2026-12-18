const contentDatabase = db.getSiblingDB("content_db");
const contentServicePassword = process.env.MONGODB_CONTENT_SERVICE_PASSWORD;
if (!contentServicePassword) throw new Error("Missing MongoDB content service password.");
contentDatabase.createUser({
    user: "content_service",
    pwd: contentServicePassword,
    roles: [{role: "readWrite", db: "content_db"}]
});
print("Content service database account created.");
