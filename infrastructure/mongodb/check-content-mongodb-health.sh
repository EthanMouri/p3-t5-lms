#!/usr/bin/env bash
set -euo pipefail

connection='mongodb://127.0.0.1:27017/?directConnection=true&serverSelectionTimeoutMS=4000'

# Check for the final primary and a working service account, not the temporary seed server.
if mongosh "$connection" --quiet \
    --username content_service --password "$MONGODB_CONTENT_SERVICE_PASSWORD" \
    --authenticationDatabase content_db --eval '
        const hello = db.adminCommand({hello: 1});
        if (hello.setName !== "content-replica-set" || !hello.isWritablePrimary) quit(1);
        quit(db.getSiblingDB("content_db").getCollectionNames().includes("lessons_mongo") ? 0 : 1);
    ' >/dev/null 2>&1; then
    exit 0
fi

# Only the authenticated administrator may initialize a previously unconfigured
# replica set. The temporary standalone bootstrap server is deliberately ignored.
mongosh "$connection" --quiet \
    --username "$MONGO_INITDB_ROOT_USERNAME" --password "$MONGO_INITDB_ROOT_PASSWORD" \
    --authenticationDatabase admin --eval '
        const hello = db.adminCommand({hello: 1});
        if (hello.setName || hello.isreplicaset !== true) quit(1);
        try {
            const result = db.adminCommand({
                replSetInitiate: {
                    _id: "content-replica-set",
                    members: [{_id: 0, host: "mongodb:27017"}]
                }
            });
            if (result.ok !== 1) quit(1);
            print("Initialized local content replica set; waiting for primary election.");
        } catch (error) {
            if (error.codeName !== "AlreadyInitialized" && error.code !== 23) {
                print("Replica set initialization is not ready: " + error.codeName);
            }
        }
        quit(1);
    ' || true
# Allow the next health check to confirm the primary is ready.
exit 1
