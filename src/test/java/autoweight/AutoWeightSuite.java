package autoweight;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.function.Executable;
import org.opentest4j.TestAbortedException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@EnabledIfSystemProperty(named = "aw.enabled", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AutoWeightSuite {
    private final Devices devices = new Devices();
    private final List<DynamicTest> selected = new ArrayList<>();
    private final Path out = Path.of("target", "autoweight");
    private final String scope = System.getProperty("aw.scope", "all");
    private final String id = System.getProperty("aw.id", "");
    private final List<String> failed = new ArrayList<>();
    private final List<String> results = new ArrayList<>();
    private Set<String> retry;
    private int executed;

    @TestFactory List<DynamicTest> scenarios() throws Exception {
        Files.createDirectories(out);
        if (Boolean.getBoolean("aw.retry")) retry = Set.copyOf(Files.readAllLines(out.resolve("failed.txt")));
        new LiveChecks(devices).register(this);
        new Observations().register(this);
        new ApiChecks().register(this);
        if (selected.isEmpty()) throw new IllegalArgumentException("No matching AutoWeight checks");
        return selected;
    }

    void check(String platform, String key, String expectation, Executable steps) {
        String name = platform + "." + key;
        if (!scope.equals("all") && !scope.equals(platform)) return;
        if (!id.isEmpty() && !key.startsWith(id + ".")) return;
        String variant = System.getProperty("aw.variant", "");
        if (!variant.isEmpty() && !name.equals(variant)) return;
        if (retry != null && !retry.contains(name)) return;
        selected.add(dynamicTest(name, () -> {
            Instant start = Instant.now();
            String result = "PASS";
            try {
                devices.beforeCheck(out, name);
                steps.execute();
                executed++;
            } catch (TestAbortedException missing) {
                result = "BLOCKED " + missing.getMessage();
                throw missing;
            } catch (Throwable problem) {
                executed++;
                failed.add(name);
                devices.captureBeforeRestore();
                result = problem instanceof AssertionError ? "MISMATCH " + problem.getMessage()
                        : "ERROR " + problem.getClass().getSimpleName();
                var step = java.util.Arrays.stream(problem.getStackTrace())
                        .filter(frame -> frame.getClassName().startsWith("autoweight."))
                        .findFirst().map(StackTraceElement::toString).orElse("unknown step");
                result += " at " + step;
                // Do not export driver capabilities, raw page sources or device logs.
                var failure = new AssertionError(name + " " + result);
                failure.setStackTrace(java.util.Arrays.stream(problem.getStackTrace())
                        .filter(frame -> frame.getClassName().startsWith("autoweight."))
                        .toArray(StackTraceElement[]::new));
                throw failure;
            } finally {
                long millis = java.time.Duration.between(start, Instant.now()).toMillis();
                results.add("<tr><td>" + name + "</td><td>" + escape(expectation) + "</td><td>"
                        + escape(result) + "</td><td>" + start + "</td><td>" + millis + "</td></tr>");
                Files.writeString(out.resolve("index.html"), "<!doctype html><meta charset=utf-8>"
                        + "<title>AutoWeight</title><style>body{font:16px system-ui}td,th{padding:8px;"
                        + "border-bottom:1px solid #ccc;text-align:left}</style><h1>AutoWeight</h1>"
                        + "<table><tr><th>Variant<th>Expected<th>Observed<th>UTC<th>ms</tr>"
                        + String.join("\n", results) + "</table>");
                Files.write(out.resolve("failed.txt"), failed);
            }
        }));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @AfterAll void close() {
        devices.close();
        if (!selected.isEmpty() && executed == 0)
            throw new IllegalStateException("All selected checks blocked. See target/autoweight/index.html");
    }
}
