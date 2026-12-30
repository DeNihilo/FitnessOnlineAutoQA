package autoweight;

import org.opentest4j.TestAbortedException;
import org.openqa.selenium.json.Json;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Read only an allow-listed projection of an observed client exchange. Never replay a write. */
final class ApiChecks {
    void register(AutoWeightSuite suite) {
        suite.check("api", "A07.profile", "Stored flag agrees with UI, absent/null means enabled", () -> {
            var profile = exchange("profile", "GET", "users/me/about", 200);
            Object flag = profile.get("client_weight_adaptation_enabled");
            assertTrue(flag == null || flag instanceof Boolean);
            assertEquals(!Boolean.FALSE.equals(flag), profile.get("uiEnabled"));
        });
        suite.check("api", "B01.config", "Core 2 response and feature availability", () -> {
            var config = exchange("config", "GET", "weight_adaptation/config?core=2", 200);
            assertInstanceOf(Boolean.class, config.get("enabled"));
            assertEquals(config.get("expectedEnabled"), config.get("enabled"));
        });
        for (String stage : new String[]{"start", "set"}) {
            suite.check("api", "B06." + stage, "201, actual and advice linked to pre-save values", () -> {
                var set = exchange(stage, "POST", "courses/completed_sets", 201);
                assertAdvice(stage, set);
            });
        }
        for (int code : new int[]{0, 1, 2}) {
            suite.check("api", "B09.rating" + code, "204 and correct latest set for answer " + code, () -> {
                var rating = exchange("rating" + code, "PATCH", "courses/completed_sets/:guid/advice", 204);
                assertNumber(code, rating.get("rating"), "rating");
                assertEquals(true, rating.get("courseMatches"));
                assertEquals(true, rating.get("latestSetMatches"));
            });
        }
    }

    static void assertNumber(Number expected, Object actual, String field) {
        Number number = assertInstanceOf(Number.class, actual, field);
        assertEquals(0, new BigDecimal(expected.toString()).compareTo(new BigDecimal(number.toString())),
                () -> field + " expected " + expected + " but was " + number);
    }

    static void assertAdvice(String stage, Map<String, Object> set) {
        assertEquals(stage, set.get("moment"));
        for (String key : new String[]{"version", "reason"}) {
            String value = assertInstanceOf(String.class, set.get(key), key).strip();
            assertFalse(value.isBlank() || "null".equalsIgnoreCase(value), key);
        }
        for (String field : new String[]{"weight", "plan_weight", "plan_reps", "actualKg"}) {
            String expected = "expected_" + field;
            assertTrue(set.containsKey(expected) && set.containsKey(field), "Missing field or baseline: " + field);
            if ("plan_weight".equals(field) && set.get(expected) == null) {
                assertNull(set.get(field), field);
            } else {
                assertNumber(assertInstanceOf(Number.class, set.get(expected), expected), set.get(field), field);
            }
        }
    }

    private Map<String, Object> exchange(String type, String method, String path, int status) throws Exception {
        Path input = Path.of(Devices.required("AW_EXCHANGES"), type + ".json");
        if (!Files.isRegularFile(input)) throw new TestAbortedException("Missing sanitized " + type);
        Map<String, Object> data = new Json().toType(Files.readString(input), Json.MAP_TYPE);
        assertTrue("client".equals(data.get("source")), "Requires captured client exchange");
        assertTrue(method.equals(data.get("method")) && path.equals(data.get("route")), "Wrong route");
        assertNumber(status, data.get("status"), "status");
        return data;
    }
}
