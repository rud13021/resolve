package com.ssafy.resolve;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "jwt.secret=test-secret-key-for-context-loads-0123456789",
        "jwt.access-token-expiration-ms=3600000"
})
class ResolveApplicationTests {

    @Test
    void contextLoads() {
    }
}
