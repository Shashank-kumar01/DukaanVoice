package com.dukaanvoice.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:prod_test_db;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.jwt.secret=this-is-a-very-strong-production-test-secret-key-32chars"
})
public class ProductionProfileConfigurationTest {

    @Autowired
    private Environment environment;

    @Test
    @DisplayName("Verify that server.tomcat.keep-alive-timeout is loaded as 65s under prod profile")
    void testProdProfileKeepAliveTimeoutConfigured() {
        String keepAlive = environment.getProperty("server.tomcat.keep-alive-timeout");
        assertNotNull(keepAlive, "server.tomcat.keep-alive-timeout must be configured in application-prod.properties");
        assertEquals("65s", keepAlive, "Tomcat keep-alive timeout must be 65s");
    }
}
