// Create content-owned collections. No service reads another service's database.
const contentDatabase = db.getSiblingDB("content_db");
const integer = { bsonType: ["int", "long"] };
const text = { bsonType: "string" };
const nullableText = { bsonType: ["string", "null"] };
const date = { bsonType: "date" };
const nullableDate = { bsonType: ["date", "null"] };
const audit = { created_at: date, created_by: integer, modified_at: nullableDate, modified_by: { bsonType: ["int", "long", "null"] } };
function createCollection(name, required, properties) {
    contentDatabase.createCollection(name, {
        validator: { $jsonSchema: { bsonType: "object", required, properties } },
        validationLevel: "strict",
        validationAction: "error"
    });
}

createCollection("course_modules", ["_id", "module_id", "class_id", "name", "position", "created_by", "created_at"], {
    _id: text, module_id: text, class_id: integer, name: text,
    position: { ...integer, minimum: 0 }, created_by: integer, created_at: date
});
contentDatabase.course_modules.createIndex({ module_id: 1 }, { unique: true });
contentDatabase.course_modules.createIndex({ class_id: 1, position: 1 });

createCollection("module_items", ["_id", "item_id", "class_id", "module_id", "kind", "lesson_id", "assessment_id", "position"], {
    _id: text, item_id: text, class_id: integer, module_id: text, kind: { enum: ["LESSON", "ASSESSMENT"] },
    lesson_id: nullableText, assessment_id: { bsonType: ["int", "long", "null"] },
    position: { ...integer, minimum: 0 }
});
const moduleItemValidation = contentDatabase.runCommand({ collMod: "module_items", validator: {
    $and: [
        { $jsonSchema: { bsonType: "object", required: ["_id","item_id","class_id","module_id","kind","lesson_id","assessment_id","position"], properties: {
            _id: text, item_id: text, class_id: integer, module_id: text, kind: { enum: ["LESSON","ASSESSMENT"] },
            lesson_id: nullableText, assessment_id: { bsonType: ["int","long","null"] }, position: { ...integer, minimum: 0 }
        } } },
        { $or: [
            {kind: "LESSON", lesson_id: {$type: "string"}, assessment_id: null},
            {kind: "ASSESSMENT", lesson_id: null, assessment_id: {$type: "number"}}
        ] }
    ]
} });
if (!moduleItemValidation.ok) throw new Error("Could not install module item validation.");
contentDatabase.module_items.createIndex({item_id: 1}, {unique: true});
contentDatabase.module_items.createIndex({module_id: 1, position: 1});
contentDatabase.module_items.createIndex({lesson_id: 1}, {unique: true, partialFilterExpression: {lesson_id: {$type: "string"}}});
contentDatabase.module_items.createIndex({assessment_id: 1}, {unique: true, partialFilterExpression: {assessment_id: {$type: "number"}}});

createCollection("lesson_completion", ["_id","user_id","class_id","lesson_id","completed_at","created_at","created_by","modified_at","modified_by"], {
    _id: text, user_id: integer, class_id: integer, lesson_id: text, completed_at: date, ...audit
});
contentDatabase.lesson_completion.createIndex({user_id: 1, lesson_id: 1}, {unique:true});
contentDatabase.lesson_completion.createIndex({class_id: 1, user_id: 1});

createCollection("lessons_mongo", ["_id","class_id","module_id","version","draft","published","created_at","created_by","modified_at","modified_by"], {
    _id: text, class_id: integer, module_id: text, version: { ...integer, minimum: 1 },
    draft: {bsonType: "object"}, published: {bsonType: ["object","null"]}, ...audit, deleted_at: nullableDate
});
contentDatabase.lessons_mongo.createIndex({class_id: 1,module_id: 1});

// Local projection of course publication status; never the authoritative course catalogue.
createCollection("course_references", ["_id","class_id","course_status","synced_at"], {
    _id: integer, class_id: integer, course_status: {enum: ["DRAFT","PUBLISHED","ARCHIVED"]}, synced_at: date
});
contentDatabase.course_references.createIndex({class_id: 1}, {unique:true});

// Supporting collections for future event publication/consumption.
createCollection("outbox_events", ["_id","event_id","aggregate_type","aggregate_id","event_type","payload","status","created_at"], {
    _id: text, event_id: text, aggregate_type: text, aggregate_id: text, event_type: text, payload: {},
    status: {enum: ["NEW","SENT"]}, created_at: date, sent_at: nullableDate
});
contentDatabase.outbox_events.createIndex({event_id:1},{unique:true});
contentDatabase.outbox_events.createIndex({status:1,created_at:1});
createCollection("processed_events", ["event_id","consumer_name","processed_at"], {
    event_id: text, consumer_name: text, processed_at: date
});
contentDatabase.processed_events.createIndex({event_id:1,consumer_name:1},{unique:true});
print("Content collections initialized.");

// Replay-safe assessment reference markers, owned by Content Service.
if (!contentDatabase.getCollectionNames().includes("assessment_reference_versions")) contentDatabase.createCollection("assessment_reference_versions");
