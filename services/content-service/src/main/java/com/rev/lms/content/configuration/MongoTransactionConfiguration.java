package com.rev.lms.content.configuration;

import com.mongodb.connection.ClusterConnectionMode;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class MongoTransactionConfiguration {

    // The application runs on the host at localhost:27019, not inside the Docker
    // network where MongoDB advertises mongodb:27017. Use the published endpoint.
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    public MongoClientSettingsBuilderCustomizer contentReplicaSetConnection() {
        return builder -> builder.applyToClusterSettings(cluster -> cluster
                .mode(ClusterConnectionMode.SINGLE)
                .requiredReplicaSetName("content-replica-set"));
    }

    @Bean
    public MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory databaseFactory) {
        return new MongoTransactionManager(databaseFactory);
    }
}
