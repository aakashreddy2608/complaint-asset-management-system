package com.example.demo;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MongoConnectivityTests {

    @Autowired
    private MongoClient mongoClient;

    @Value("${spring.mongodb.uri}")
    private String mongoUri;

    @Test
    void configuredDatabaseIsReachable() {
        String databaseName = new ConnectionString(mongoUri).getDatabase();
        MongoDatabase database = mongoClient.getDatabase(databaseName);

        Document result = database.runCommand(new Document("ping", 1));

        assertThat(result.getDouble("ok")).isEqualTo(1.0);
    }
}
