package tests.android;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;

import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

import pages.android.WorkoutExecutionPage;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

abstract class ExerciseSession {
    static final String PKG = "fitness.online.app";

    static final String SQUAT = "Barbell squats", SIDE = "Elbow side plank", PLANK = "Plank";

    AndroidDriver d;

    WorkoutExecutionPage page;

    Path out;

    String name;

    boolean recording, authorized;

    String ownedDay;

    final String course = System.getenv("FO_COURSE");

    @BeforeAll
    void connect() throws Exception {
        String device = System.getenv("FO_DEVICE");
        assumeTrue(
                device != null
                        && !device.isBlank()
                        && course != null
                        && course.contains("R24")
                        && System.getenv("FO_OUTPUT") != null,
                "Dedicated disposable R24 course required");
        out =
                Files.createDirectories(
                        Path.of(System.getenv("FO_OUTPUT"), "run-" + System.currentTimeMillis()));
        UiAutomator2Options o =
                new UiAutomator2Options().setUdid(device).setSystemPort(8251).setNoReset(true);
        d = new AndroidDriver(URI.create("http://127.0.0.1:4749").toURL(), o);
        d.setSetting("waitForIdleTimeout", 150);
        page = new WorkoutExecutionPage(d);
    }

    @AfterAll
    void disconnect() {
        if (d != null) d.quit();
    }

    By id(String key) {
        return By.id(PKG + ":id/" + key);
    }

    By text(String t) {
        return By.xpath("//*[@text='" + t + "']");
    }

    WebElement get(By by) {
        return new WebDriverWait(d, Duration.ofSeconds(6))
                .until(
                        x ->
                                x.findElements(by).stream()
                                        .filter(WebElement::isDisplayed)
                                        .findFirst()
                                        .orElse(null));
    }

    WebElement el(String key) {
        return get(id(key));
    }

    boolean has(By by) {
        return !d.findElements(by).isEmpty();
    }

    void tap(String key) {
        el(key).click();
    }

    void click(String s) {
        get(text(s)).click();
    }

    void back() {
        d.navigate().back();
    }

    void eq(String key, String t) {
        assertEquals(t, el(key).getText(), key);
    }

    void fill(String key, String v) {
        d.executeScript(
                "mobile: replaceElementValue",
                Map.of("elementId", ((RemoteWebElement) el(key)).getId(), "text", v));
    }

    void shot(String label) throws Exception {
        Files.write(out.resolve(name + "-" + label + ".png"), d.getScreenshotAs(OutputType.BYTES));
    }

    void video() {
        d.startRecordingScreen(
                new io.appium.java_client.android.AndroidStartScreenRecordingOptions()
                        .withBitRate(1200000)
                        .withVideoSize("720x1560"));
        recording = true;
    }

    @BeforeEach
    void guard(TestInfo info) throws Exception {
        authorized = false;
        name = info.getTestMethod().orElseThrow().getName();
        if (info.getTags().contains("prepared")) {
            assumeTrue(
                    name.equals(System.getenv("FO_PREPARED")),
                    "Missing isolated fixture for " + name);
            assertEquals(PKG, d.getCurrentPackage());
            get(text(required("MARKER")));
            authorized = true;
            shot("prepared");
            return;
        }
        assertEquals(PKG, d.getCurrentPackage());
        get(text(course));
        get(text("R24A"));
        get(text("R24B"));
        get(text("R24C"));
        assumeTrue(!has(id("begin_timer")), "Active workout on device");
        authorized = true;
        shot("days");
    }

    @AfterEach
    void evidence(TestInfo info) throws Exception {
        if (d == null || !authorized) return;
        try {
            shot("result");
            if (recording) {
                recording = false;
                Files.write(
                        out.resolve(name + ".mp4"),
                        Base64.getDecoder().decode(d.stopRecordingScreen()));
            }
        } finally {
            if (ownedDay != null && PKG.equals(d.getCurrentPackage()) && has(text(course)))
                click("R24" + ownedDay);
            if (ownedDay != null
                    && PKG.equals(d.getCurrentPackage())
                    && !has(By.id("android:id/message"))
                    && (has(id("add"))
                            || has(id("timer_text"))
                            || has(id("tv_info"))
                            || has(id("day_title")))) {
                returnToActive(ownedDay);
            }
            Files.writeString(
                    out.resolve("events.csv"),
                    name + "," + info.getDisplayName() + "," + System.currentTimeMillis() + "\n",
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        }
    }

    void day(String suffix) {
        click("R24" + suffix);
        eq("day_title", "R24" + suffix);
        get(text("BEGIN WORKOUT"));
    }

    void open(String title) {
        click(title);
        el("timer_text");
        get(text(title));
        if (!has(id("add"))) revealForm();
        el("add");
    }

    void days() {
        if (has(id("timer_text"))) {
            back();
            el("day_title");
        }
        if (has(id("day_title"))) back();
        get(text(course));
    }

    void draft(String w, String r) {
        day("A");
        open(SQUAT);
        page.enterWeight(w);
        page.enterRepeats(r);
        eq("value", w);
        eq("repeats", r);
    }

    void route(String route, String w, String r) throws Exception {
        draft(w, r);
        if (!has(id("comment"))) tap("add_comment");
        fill("comment", "Draft" + w);
        if (d.isKeyboardShown()) d.hideKeyboard();
        eq("comment", "Draft" + w);
        shot("before");
        if (route.equals("tv_action")) {
            if (!has(text("Chart"))) swipeUp();
            if (!has(text("Chart"))) {
                days();
                org.junit.jupiter.api.Assumptions.abort("History chart unavailable");
            }
        }
        tap(route);
        if (route.equals("tv_action")) {
            get(text("Days"));
            shot("chart");
        } else
            new WebDriverWait(d, Duration.ofSeconds(6))
                    .until(x -> !has(id("add")) || !has(id("value")));
        if (route.startsWith("bottom")) tap("bottom_navigation_trainings");
        else back();
        if (!has(id("value"))) swipeUp();
        el("value");
        shot("after");
        try {
            assertAll(
                    () -> eq("value", w), () -> eq("repeats", r), () -> eq("comment", "Draft" + w));
        } finally {
            days();
        }
    }

    void revealForm() {
        Dimension s = d.manage().window().getSize();
        d.executeScript(
                "mobile: scrollGesture",
                Map.of(
                        "left",
                        20,
                        "top",
                        s.height / 2,
                        "width",
                        s.width - 40,
                        "height",
                        s.height / 3,
                        "direction",
                        "down",
                        "percent",
                        0.48,
                        "speed",
                        700));
    }

    void swipeUp() {
        Dimension s = d.manage().window().getSize();
        d.executeScript(
                "mobile: swipeGesture",
                Map.of(
                        "left",
                        20,
                        "top",
                        s.height / 4,
                        "width",
                        s.width - 40,
                        "height",
                        s.height / 2,
                        "direction",
                        "up",
                        "percent",
                        0.85));
    }

    void begin() {
        String selected = el("day_title").getText();
        assertTrue(List.of("R24A", "R24B", "R24C").contains(selected));
        tap("begin_button");
        new WebDriverWait(d, Duration.ofSeconds(6))
                .until(
                        x ->
                                d.getCurrentPackage().endsWith("permissioncontroller")
                                        || has(text("BEGIN"))
                                        || has(id("finish_button"))
                                        || has(id("timer_text")));
        if (d.getCurrentPackage().endsWith("permissioncontroller")) back();
        new WebDriverWait(d, Duration.ofSeconds(6))
                .until(
                        x ->
                                has(text("BEGIN"))
                                        || has(id("finish_button"))
                                        || has(id("timer_text")));
        if (has(text("BEGIN"))) click("BEGIN");
        new WebDriverWait(d, Duration.ofSeconds(6))
                .until(x -> has(id("finish_button")) || has(id("timer_text")));
        ownedDay = selected.substring(3);
        if (has(id("timer_text")) || has(id("tv_info"))) back();
        el("finish_button");
    }

    void timer(String exercise) throws Exception {
        day("A");
        begin();
        open(exercise);
        eq("repeats_text", "20");
        eq("timer_text", "START");
        assertNotEquals("Begin", el("begin_timer").getText());
        video();
        shot("before");
    }

    void finishOwnDay() throws Exception {
        finishOwnDay("A");
    }

    void finishOwnDay(String suffix) throws Exception {
        shot("timerResult");
        if (has(id("timer_text")) || has(id("tv_info"))) back();
        eq("day_title", "R24" + suffix);
        if (has(id("finish_button"))) {
            tap("finish_button");
            click("YES");
        }
        new WebDriverWait(d, Duration.ofSeconds(8))
                .until(x -> has(id("begin_button")) || has(text("WORKOUT RESULTS")));
        ownedDay = null;
        if (has(text("WORKOUT RESULTS"))) {
            shot("report");
            back();
            if (has(id("tab_training_trainings"))) {
                tap("tab_training_trainings");
                if (!has(text(course))) {
                    tap("courses");
                    click(course);
                    tap("tab_training_trainings");
                }
            }
        }
        days();
    }

    double timed(int millis) throws Exception {
        eq("timer_text", "START");
        Rectangle r = el("timer_start_click").getRect();
        String tap = "input tap " + (r.x + r.width / 2) + " " + (r.y + r.height / 2);
        String stamp = "cut -d' ' -f1 /proc/uptime";
        Process p =
                new ProcessBuilder(
                                "adb",
                                "-s",
                                System.getenv("FO_DEVICE"),
                                "shell",
                                stamp
                                        + "; "
                                        + tap
                                        + "; sleep "
                                        + (millis / 1000.0)
                                        + "; "
                                        + tap
                                        + "; "
                                        + stamp)
                        .start();
        String[] times = new String(p.getInputStream().readAllBytes()).trim().split("\\s+");
        assertEquals(0, p.waitFor());
        double seconds = Double.parseDouble(times[1]) - Double.parseDouble(times[0]);
        System.out.println(name + " outer interval (s): " + seconds);
        get(text("START"));
        assertNotEquals("Begin", el("begin_timer").getText());
        return seconds;
    }

    void zero() {
        tap("timer_start_click");
        get(By.xpath("//*[@content-desc='Stop timer']"));
        new WebDriverWait(d, Duration.ofSeconds(24))
                .until(x -> has(text("START")) || has(text("Rest")));
    }

    void five(boolean stop) throws Exception {
        timer(PLANK);
        fill("value", "5");
        eq("value", "5");
        shot("five");
        try {
            if (stop) {
                double elapsed = timed(12050);
                assertTrue(elapsed >= 12 && elapsed < 12.5);
                eq("value", "12");
            } else {
                zero();
                eq("value", "20");
            }
        } finally {
            finishOwnDay();
        }
    }

    String required(String key) {
        String v = System.getenv("FO_" + key);
        assumeTrue(v != null && !v.isBlank(), "Missing fixture parameter FO_" + key);
        return v;
    }

    void unique(String label) {
        assertEquals(1, d.findElements(text(label)).size(), label);
    }

    void verifyUpgrade() throws Exception {
        String old = required("OLD_VERSION"), now = required("NEW_VERSION");
        assertNotEquals(old, now);
        Process p =
                new ProcessBuilder(
                                "adb",
                                "-s",
                                System.getenv("FO_DEVICE"),
                                "shell",
                                "dumpsys",
                                "package",
                                PKG)
                        .start();
        String packageInfo = new String(p.getInputStream().readAllBytes());
        assertEquals(0, p.waitFor());
        assertTrue(packageInfo.lines().anyMatch(line -> line.trim().equals("versionName=" + now)));
        assertTrue(
                packageInfo
                        .lines()
                        .anyMatch(
                                line ->
                                        line.trim()
                                                .equals(
                                                        "firstInstallTime="
                                                                + required("FIRST_INSTALL"))),
                "Install timestamp changed");
    }

    List<String> rows() {
        return d.findElements(id("tv_info")).stream().map(WebElement::getText).toList();
    }

    void history() {
        swipeUp();
        el("tv_info");
    }

    By contains(String part) {
        return By.xpath("//*[contains(@text,'" + part + "')]");
    }

    void notification(String exercise, String phase, String label, boolean follow)
            throws Exception {
        d.openNotifications();
        try {
            get(By.xpath("//*[contains(@resource-id,'expandableNotificationRow')]"));
            if (!has(contains(exercise)) && has(contains("Time for rest ended"))) {
                get(By.xpath(
                                "//*[contains(@text,'Time for rest"
                                    + " ended')]/ancestor::*[contains(@resource-id,'expandableNotificationRow')][1]//*[contains(@resource-id,'expand_button')]"))
                        .click();
            }
            WebElement title = get(contains(exercise));
            if (!has(contains(phase))) {
                get(By.xpath(
                                "//*[contains(@text,'"
                                        + exercise
                                        + "')]/ancestor::*[contains(@resource-id,'expandableNotificationRow')][1]//*[@content-desc='Expand']"))
                        .click();
                title = get(contains(exercise));
            }
            get(contains(phase));
            Rectangle box = title.getRect();
            var img =
                    javax.imageio.ImageIO.read(
                            new java.io.ByteArrayInputStream(d.getScreenshotAs(OutputType.BYTES)));
            int top = Math.max(0, box.y - 135);
            javax.imageio.ImageIO.write(
                    img.getSubimage(0, top, img.getWidth(), Math.min(295, img.getHeight() - top)),
                    "png",
                    out.resolve(name + "-" + label + ".png").toFile());
            assertTrue(title.getText().contains(exercise));
            if (follow) title.click();
        } finally {
            if (!follow) {
                back();
                el("timer_text");
            }
        }
        if (follow) {
            el("timer_text");
            shot("opened");
            assertTrue(
                    has(text(exercise)),
                    "Notification for " + exercise + " opened a different exercise");
        }
    }

    void restEnd(String initial) {
        new WebDriverWait(d, Duration.ofSeconds(5))
                .until(x -> !initial.equals(el("timer_text").getText()));
        new WebDriverWait(d, Duration.ofSeconds(140), Duration.ofMillis(750))
                .until(x -> has(id("progress_timer")) && !has(id("timer_start_click")));
    }

    void hold(WebElement row) {
        d.executeScript(
                "mobile: longClickGesture",
                Map.of("elementId", ((RemoteWebElement) row).getId(), "duration", 850));
    }

    void other(String suffix, String exercise) {
        el("finish_button");
        back();
        get(text(course));
        click("R24" + suffix);
        eq("day_title", "R24" + suffix);
        open(exercise);
    }

    void conflict(String action) throws Exception {
        WebElement consent =
                get(
                        By.xpath(
                                "//*[translate(@text,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ')='"
                                        + action
                                        + "']"));
        shot("conflict" + action);
        assertTrue(d.getPageSource().toLowerCase().contains("workout"));
        consent.click();
    }

    void returnToActive(String suffix) throws Exception {
        if (has(id("timer_text")) || has(id("tv_info"))) back();
        el("day_title");
        if (!el("day_title").getText().equals("R24" + suffix)) {
            back();
            get(text(course));
            click("R24" + suffix);
        }
        eq("day_title", "R24" + suffix);
        el("finish_button");
        finishOwnDay(suffix);
    }

    static final String SMITH = "Smith machine horizontal bench press";

    static final String HACK = "Narrow stance hack squat";

    static final String AIR = "Air squats";

    void crossSet(String kg, String reps) throws Exception {
        page.enterWeight(kg);
        page.enterRepeats(reps);
        eq("value", kg);
        eq("repeats", reps);
        shot("draft");
        page.addSet();
        conflict("ADD");
        if (has(text("NO"))) click("NO");
    }

    WebElement historyRow(String exact) {
        return get(
                By.xpath(
                        "//*[@resource-id='"
                                + PKG
                                + ":id/click_container'][.//*[@text='"
                                + exact
                                + "']]"));
    }

    int calendar(String label) throws Exception {
        get(text(course));
        tap("tab_training_dashboard");
        By today =
                By.xpath(
                        "//*[contains(@content-desc,'Today') and"
                                + " contains(@resource-id,'calendar_day_view')]");
        if (!has(today)) swipeUp();
        get(today).click();
        get(text("WORKOUT RESULTS"));
        shot(label);
        return d.findElements(By.xpath("//*[@text and starts-with(@text,'Entry #')]")).stream()
                .mapToInt(e -> Integer.parseInt(e.getText().substring(7)))
                .max()
                .orElseThrow();
    }

    void listFromCalendar() {
        back();
        tap("tab_training_trainings");
        get(text(course));
    }
}
