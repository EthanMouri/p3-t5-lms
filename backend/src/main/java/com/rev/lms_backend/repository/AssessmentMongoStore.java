/** Owns the assessment feature's Mongo connection, using the existing LMS_MONGO_URI setting. */
package com.rev.lms_backend.repository;

import com.mongodb.ConnectionString;
import com.mongodb.client.*;

import jakarta.annotation.PreDestroy;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class AssessmentMongoStore {
    private final MongoClient client;
    private final MongoDatabase database;

    /** A blank URI lets unrelated features start; assessment requests report 503 when used. */
    public AssessmentMongoStore(@Value("${lms.mongo.uri:}") String uri) {
        if (uri.isBlank()) {
            client = null;
            database = null;
        } else {
            var connection = new ConnectionString(uri);
            client = MongoClients.create(connection);
            database =
                    client.getDatabase(
                            connection.getDatabase() == null
                                    ? "lms_content"
                                    : connection.getDatabase());
        }
    }

    /** Only repositories request collections; credentials are never included in HTTP errors. */
    public MongoCollection<Document> collection(String name) {
        if (database == null)
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Set LMS_MONGO_URI to enable assessments.");
        return database.getCollection(name);
    }

    /** Closes this owned client when Spring stops. */
    @PreDestroy
    public void close() {
        if (client != null) client.close();
    }
}
