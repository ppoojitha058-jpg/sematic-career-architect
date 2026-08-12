package com.career.architect.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import javax.sql.DataSource;
import java.sql.Connection;

@Configuration
public class DatabaseConfig {

    private final DataSource dataSource;
    private final MongoTemplate mongoTemplate;

    public DatabaseConfig(DataSource dataSource, MongoTemplate mongoTemplate) {
        this.dataSource = dataSource;
        this.mongoTemplate = mongoTemplate;
    }

    @PostConstruct
    public void checkConnections() {
        System.out.println("--- Database Connectivity Check ---");
        try (Connection connection = dataSource.getConnection()) {
            System.out.println("✅ PostgreSQL: Connected (" + connection.getMetaData().getDatabaseProductName() + ")");
        } catch (Exception e) {
            System.err.println("❌ PostgreSQL: Connection Failed! " + e.getMessage());
        }

        try {
            mongoTemplate.getDb().listCollectionNames();
            System.out.println("✅ MongoDB: Connected (" + mongoTemplate.getDb().getName() + ")");
        } catch (Exception e) {
            System.err.println("❌ MongoDB: Connection Failed! " + e.getMessage());
        }
        System.out.println("-----------------------------------");
    }
}
