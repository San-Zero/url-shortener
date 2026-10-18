package com.urlshortener.backend.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
@TestPropertySource(properties = "jwt.secret=test-only-secret-not-for-production-0123456789")
abstract class IntegrationTestBase {

    @ServiceConnection
    static PostgreSQLContainer<?> postgreSQLContainer = new PostgreSQLContainer<>("postgres:16");

    @ServiceConnection
    static GenericContainer<?> redisContainer = new GenericContainer<>("redis:7").withExposedPorts(6379);

    // Keep these containers alive until all tests are finished.
    // This is necessary because the containers are shared between all tests.
    static {
        postgreSQLContainer.start();
        redisContainer.start();
    }
}
