package com.lostgifts.server.config;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DotenvEnvironmentPostProcessorTest {

    @Test
    void parseDotenvStripsSurroundingQuotesAndIgnoresComments() {
        Map<String, Object> parsed = DotenvEnvironmentPostProcessor.parseDotenv(List.of(
                "# Comment line",
                "",
                "PORT=4000",
                "CRYPTO_KEY=\"IamUchihaSasuke\"",
                "AUTH_PASS=\"ogim hjcz djtf bwka\"",
                "SINGLE_QUOTED='hello world'"
        ));

        assertEquals("4000", parsed.get("PORT"));
        assertEquals("IamUchihaSasuke", parsed.get("CRYPTO_KEY"));
        assertEquals("ogim hjcz djtf bwka", parsed.get("AUTH_PASS"));
        assertEquals("hello world", parsed.get("SINGLE_QUOTED"));
    }
}
