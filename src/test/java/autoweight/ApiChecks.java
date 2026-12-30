package autoweight;

import org.opentest4j.TestAbortedException;
import org.openqa.selenium.json.Json;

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
                assertEquals(stage, set.get("moment"));
                assertFalse(String.valueOf(set.getOrDefault("version", "")).isBlank());
                assertNotNull(set.get("reason"));
                for (String field : new String[]{"weight", "plan_weight", "plan_reps", "actualKg"}) {
                    assertInstanceOf(Number.class, set.get("expected_" + field));
                    assertEquals(set.get("expected_" + field), set.get(field), field);
                }
            });
        }
        for (int code : new int[]{0, 1, 2}) {
            suite.check("api", "B09.rating" + code, "204 and correct latest set for answer " + code, () -> {
                var rating = exchange("rating" + code, "PATCH", "courses/completed_sets/:guid/advice", 204);
                assertEquals(code, ((Number) rating.get("rating")).intValue());
                assertEquals(true, rating.get("courseMatches"));
                assertEquals(true, rating.get("latestSetMatches"));
            });
        }
    }

    private Map<String, Object> exchange(String type, String method, String path, int status) throws Exception {
        Path input = Path.of(Devices.required("AW_EXCHANGES"), type + ".json");
        if (!Files.isRegularFile(input)) throw new TestAbortedException("Missing sanitized " + type);
        Map<String, Object> data = new Json().toType(Files.readString(input), Json.MAP_TYPE);
        assertTrue("client".equals(data.get("source")), "Requires captured client exchange");
        assertTrue(method.equals(data.get("method")) && path.equals(data.get("route")), "Wrong route");
        assertEquals(status, ((Number) data.get("status")).intValue());
        return data;
    }
}
