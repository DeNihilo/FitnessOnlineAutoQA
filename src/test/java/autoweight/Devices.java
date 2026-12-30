package autoweight;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import org.opentest4j.TestAbortedException;
import utils.AndroidConfig;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.By;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Attach to the foreground session only. No account lifecycle or installation. */
final class Devices implements AutoCloseable {
    private AndroidDriver driver;

    static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new TestAbortedException("Set " + key);
        return value;
    }

    private static String adb(String address, String... command) throws Exception {
        var args = new ArrayList<>(List.of("adb", "-s", address));
        args.addAll(List.of(command));
        Process process = new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            process.onExit().orTimeout(18, TimeUnit.SECONDS).exceptionally(e -> process.destroyForcibly());
            byte[] data = process.getInputStream().readAllBytes();
            if (process.waitFor() != 0) throw new TestAbortedException("Check ADB connection");
            return new String(data, StandardCharsets.UTF_8).trim();
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static String verify(String role) throws Exception {
        String address = required("AW_" + role);
        String model = adb(address, "shell", "getprop", "ro.product.model");
        String serial = adb(address, "shell", "getprop", "ro.serialno");
        if (!required("AW_" + role + "_MODEL").equals(model) || serial.isBlank()
                || !serial.equals(required("AW_" + role + "_SERIAL"))) {
            throw new TestAbortedException("Check device identity for " + role);
        }
        if (!adb(address, "shell", "pm", "path", AndroidConfig.APP_PACKAGE).startsWith("package:"))
            throw new TestAbortedException("Install the test build before running");
        return address;
    }

    AndroidDriver phone() throws Exception {
        if (driver == null) {
            String phone = verify("PHONE");
            var options = new UiAutomator2Options();
            options.setUdid(phone);
            options.setNoReset(true);
            options.setFullReset(false);
            options.setSystemPort(Integer.getInteger("aw.systemPort", 8284));
            options.setNewCommandTimeout(Duration.ofMinutes(5));
            options.setCapability("appium:autoLaunch", false);
            options.setCapability("appium:forceAppLaunch", false);
            options.setCapability("appium:shouldTerminateApp", false);
            options.setCapability("appium:skipDeviceInitialization", true);
            options.setCapability("appium:skipServerInstallation", true);
            options.setCapability("appium:skipLogcatCapture", true);
            options.setCapability("appium:settings[waitForIdleTimeout]", 250);
            var server = URI.create("http://127.0.0.1:" + Integer.getInteger("aw.port", 4723));
            driver = new AndroidDriver(server.toURL(), options);
        }
        if (!AndroidConfig.APP_PACKAGE.equals(driver.getCurrentPackage()))
            throw new TestAbortedException("Open FitnessOnline on the phone");
        return driver;
    }

    // Wear uses a separate addressed ADB stream. No second Appium port or helper APK.
    String watch() throws Exception {
        String address = verify("WATCH");
        if (required("AW_WATCH_SERIAL").equals(System.getenv("AW_PHONE_SERIAL")))
            throw new TestAbortedException("Duplicate physical device");
        adb(address, "shell", "input", "keyevent", "WAKEUP");
        String xml = adb(address, "shell", "-tt", "uiautomator", "dump", "/dev/tty");
        if (!xml.contains("package=\"" + AndroidConfig.APP_PACKAGE + "\""))
            throw new TestAbortedException("Open the same exercise on the watch");
        var fields = Pattern.compile("(?:text|content-desc)=\"([^\"]+)\"").matcher(xml);
        var visible = new StringBuilder();
        while (fields.find()) visible.append(fields.group(1)).append('\n');
        return visible.toString();
    }

    private Runnable pendingDiagnostic;

    void beforeCheck(Path folder, String name) {
        pendingDiagnostic = () -> diagnostic(folder,name);
    }

    void captureBeforeRestore() {
        if (pendingDiagnostic == null) return;
        pendingDiagnostic.run();
        pendingDiagnostic = null;
    }

    /** Only numeric widgets from the app. No account UI, source dump or log messages. */
    private void diagnostic(Path folder, String name) {
        if (driver == null || !name.startsWith("phone.") && !name.startsWith("pair.")) return;
        try {
            if (!AndroidConfig.APP_PACKAGE.equals(driver.getCurrentPackage())) return;
            var xml = new StringBuilder("<measurements>");
            boolean captured = false;
            for (String id : List.of("value","repeats","count_text","timer_text","etWeight","etRepeat")) {
                for (var widget : driver.findElements(By.id(AndroidConfig.APP_PACKAGE + ":id/" + id))) {
                    String value = widget.getText();
                    if (!value.matches("[0-9.,:/ ]{1,12}")) continue;
                    xml.append("<").append(id).append(">").append(value).append("</").append(id).append(">");
                    if (!captured && widget.isDisplayed()) {
                        Files.write(folder.resolve(name + ".png"), widget.getScreenshotAs(OutputType.BYTES));
                        captured = true;
                    }
                }
            }
            Files.writeString(folder.resolve(name + ".xml"), xml.append("</measurements>"));
            String phone = required("AW_PHONE");
            String pid = adb(phone, "shell", "pidof", AndroidConfig.APP_PACKAGE);
            if (!pid.matches("[0-9]+")) return;
            var lines = adb(phone, "logcat", "-d", "--pid=" + pid, "-t", "100", "-v", "brief");
            var safe = Pattern.compile("FATAL EXCEPTION|ANR in fitness[.]online[.]app|"
                    + "courses/completed_sets|weight_adaptation/config|users/me/about").matcher(lines);
            StringBuilder events = new StringBuilder();
            while (safe.find()) events.append(safe.group()).append(System.lineSeparator());
            Files.writeString(folder.resolve(name + ".log"), events);
        } catch (Exception ignored) {
            // Diagnostics must not replace the first failure.
        }
    }

    @Override public void close() {
        if (driver != null) driver.quit();
    }
}
