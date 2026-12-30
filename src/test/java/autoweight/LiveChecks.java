package autoweight;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.opentest4j.TestAbortedException;
import pages.android.*;
import utils.AndroidConfig;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

final class LiveChecks {
    private final Devices devices;
    private static final Pattern PLACEHOLDERS = Pattern.compile("\\{(?:W|P|L|U[123])}|%(?:[0-9]+\\$)?s");
    private static final Pattern MASS = Pattern.compile("^[0-9]+(?:[.,][0-9]+)?$");

    LiveChecks(Devices devices) { this.devices = devices; }

    void register(AutoWeightSuite suite) {
        suite.check("phone", "L01.exercise", "No unresolved weight placeholders", this::exerciseLabels);
        suite.check("phone", "F02.position", "Correct caption and input for this stage", this::position);
        suite.check("phone", "F09.explanation", "Exercise, reason, calculation and dismissal", this::sheet);
        suite.check("wear", "W02.values", "Weight, reps and set count on watch", this::watchValues);
        suite.check("pair", "W07.current", "Same kg, reps and counter before the next set", this::sameCurrent);
        suite.check("phone", "K13.steps", "Four recommended steps, current field and explanation", this::steps);
        suite.check("phone", "F03.repetitionRing", "Repetition ring fills expected reps and suggested weight",
                () -> manual("progress_repeats"));
        suite.check("phone", "F03.setRing", "Set ring fills the suggested weight",
                () -> manual("progress_count"));
        suite.check("phone", "F06.roundtrip", "Manual kg draft survives unit switches at display precision", this::roundTrip);
        suite.check("phone", "A04.switch", "One global switch, hide and restore unrecorded advice", this::toggle);
        suite.check("phone", "F05.linear", "1000 kg survives a saved straight plan", () -> workout(false, "1000"));
        suite.check("phone", "F05.record", "Record and reopen 1000 kg in a fresh day", () -> workout(true, "1000"));
        for (int[] reps : new int[][]{{9},{10,9},{10,8},{10,10,8},{10,10,7}}) {
            String label = java.util.Arrays.stream(reps).mapToObj(String::valueOf)
                    .collect(java.util.stream.Collectors.joining("-"));
            suite.check("phone", "K06.series-" + label, "Check next dumbbell weight for " + label,
                    () -> workout(true, "20", reps));
        }
    }

    private static By id(String name) { return AppiumBy.id(AndroidConfig.APP_PACKAGE + ":id/" + name); }
    private static By text(String label) {
        if (!label.contains("'")) return By.xpath("//*[@text='" + label + "']");
        return By.xpath("//*[@text=" + quoted(label) + "]");
    }

    private static String quoted(String label) {
        if (label.contains("\"") || label.contains("\\")) throw new IllegalArgumentException("Invalid exercise title");
        return "\"" + label + "\"";
    }

    private static WebElement visible(AndroidDriver driver, By locator) {
        return new WebDriverWait(driver, Duration.ofSeconds(8))
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
    }
    private static void need(boolean present, String prerequisite) {
        if (!present) throw new TestAbortedException(prerequisite);
    }

    private AndroidDriver exercise() throws Exception {
        AndroidDriver driver = devices.phone();
        need(!driver.findElements(id("count_text")).isEmpty(), "Open the exercise and expose the set counter");
        return driver;
    }

    private void exerciseLabels() throws Exception {
        AndroidDriver driver = exercise();
        need(!driver.findElements(id("repeats_text")).isEmpty(), "Expose the repetitions");
        assertFalse(PLACEHOLDERS.matcher(driver.getPageSource()).find(), "Unresolved placeholder");
    }

    private void position() throws Exception {
        var driver = exercise();
        String[] progress = visible(driver, id("count_text")).getText().split("/");
        boolean finished = Integer.parseInt(progress[0]) >= Integer.parseInt(progress[1]);
        boolean outside = visible(driver, id("begin_timer")).getText().equals("Begin");
        boolean forecast = finished || (outside && !progress[0].equals("0"));
        assertEquals(1, driver.findElements(text(forecast ? "Next time" : "Recommended")).size());
        assertTrue(driver.findElements(text(forecast ? "Recommended" : "Next time")).isEmpty());
        if (forecast) {
            need(!driver.findElements(id("value")).isEmpty(), "Expose the unedited input");
            assertFalse(MASS.matcher(visible(driver, id("value")).getText()).matches(), "Forecast prefilled");
        }
    }

    private void sheet() throws Exception {
        var driver = exercise();
        var rows = driver.findElements(By.xpath("//*[@text='Recommended' or @text='Next time']"));
        assertEquals(1, rows.size(), "Expected one advice card on the prepared exercise");
        By heading = By.xpath("//*[@text='Why this weight' or @text='Why these weights']");
        var titles = driver.findElements(id("title")).stream().map(WebElement::getText)
                .filter(t -> !t.matches("[0-9]+/[0-9]+ .*") && !t.startsWith("See how")).toList();
        rows.get(0).click();
        try {
            String label = visible(driver, heading).getText();
            if (label.equals("Why these weights")) assertTrue(driver.getPageSource().contains("Steps:"));
            if (!titles.isEmpty()) assertTrue(titles.stream().anyMatch(t -> !t.isBlank() && !t.contains("'")
                    && !driver.findElements(text(t)).isEmpty()), "Exercise title missing");
            assertTrue(driver.getPageSource().contains("How we worked it out"), "Calculation missing");
            assertFalse(PLACEHOLDERS.matcher(driver.getPageSource()).find());
        } finally {
            if (!driver.findElements(heading).isEmpty()) driver.navigate().back();
            visible(driver, id("count_text"));
        }
    }

    private void watchValues() throws Exception {
        String watch = devices.watch();
        need(watch.matches("(?s).*\\b(?:kg|lbs)\\b.*"), "Show a weighted Wear exercise in English");
        assertTrue(Pattern.compile("(?m)^\\d+/\\d+$").matcher(watch).find(), "Missing counter");
        assertTrue(watch.contains("reps"), "Missing repetitions");
        assertFalse(PLACEHOLDERS.matcher(watch).find());
    }

    private void sameCurrent() throws Exception {
        var driver = exercise();
        String counter = visible(driver, id("count_text")).getText();
        String weight = visible(driver, id("value")).getText();
        String reps = visible(driver, id("repeats_text")).getText();
        String exerciseName = Devices.required("AW_PAIR_EXERCISE").strip();
        assertTrue(MASS.matcher(weight).matches(), "Expected numeric recommendation on phone");
        visible(driver, text("Recommended"));
        visible(driver, text(exerciseName));
        String watch = devices.watch();
        assertWatchExercise(watch, exerciseName);
        assertTrue(watch.contains("kg"), "Wear unit differs");
        assertTrue(watch.lines().anyMatch(weight::equals), "Wear weight differs");
        assertTrue(watch.lines().anyMatch(reps::equals), "Wear reps differ");
        assertTrue(watch.lines().anyMatch(counter::equals), "Wear set count differs");
        visible(driver, text(exerciseName));
        assertEquals(weight, visible(driver, id("value")).getText());
        assertEquals(reps, visible(driver, id("repeats_text")).getText());
        assertEquals(counter, visible(driver, id("count_text")).getText());
    }

    static void assertWatchExercise(String watch, String expected) {
        assertFalse(expected.isBlank(), "Missing exercise identity");
        assertTrue(watch.lines().map(String::strip).anyMatch(expected::equals),
                "Wear exercise title missing or different");
    }

    private void steps() throws Exception {
        var driver = exercise();
        String[] progress = visible(driver, id("count_text")).getText().split("/");
        int done = Integer.parseInt(progress[0]);
        need(progress[1].equals("4") && done < 4, "Unfinished 4-step pyramid");
        String current = visible(driver, id("value")).getText();
        assertTrue(MASS.matcher(current).matches(), "Pyramid advice missing");
        visible(driver, text("Recommended")).click();
        By heading = By.xpath("//*[@text='Why this weight' or @text='Why these weights']");
        try {
            need(visible(driver, heading).getText().equals("Why these weights"), "Pyramid required");
            String steps = visible(driver, By.xpath("//*[starts-with(@text,'Steps: ')]")).getText();
            String[] weights = steps.replace("Steps: ", "").replace(" kg", "").split(" · ");
            assertEquals(4, weights.length);
            assertEquals(current, weights[done]);
        } finally {
            if (!driver.findElements(heading).isEmpty()) driver.navigate().back();
            visible(driver, id("count_text"));
        }
    }

    private void manual(String ring) throws Exception {
        need("yes".equals(System.getenv("AW_DRAFT")), "Requires disposable unedited QA form");
        var driver = exercise();
        String before = visible(driver, id("count_text")).getText();
        String advised = visible(driver, id("value")).getText();
        String expectedReps = visible(driver, id("repeats_text")).getText();
        need(before.startsWith("0/") && visible(driver, id("repeats")).getText().equals("Repeats"),
                "Fresh kg input required");
        assertTrue(MASS.matcher(advised).matches(), "Initial advice missing");
        visible(driver, text(advised + " kg"));
        need(Double.parseDouble(advised.replace(',', '.')) != 33.0, "Use a suggestion different from the draft");
        var input = new WorkoutExecutionPage(driver);
        try {
            input.enterWeight("33");
            assertEquals("33", visible(driver, id("value")).getText());
            visible(driver, id(ring)).click();
            var wait = new WebDriverWait(driver, Duration.ofSeconds(5));
            if (ring.equals("progress_repeats"))
                wait.until(ExpectedConditions.textToBe(id("repeats"), expectedReps));
            wait.until(ExpectedConditions.textToBe(id("value"), advised));
            assertEquals(advised, visible(driver, id("value")).getText());
            assertEquals(before, visible(driver, id("count_text")).getText());
        } catch (AssertionError failed) {
            devices.captureBeforeRestore();
            throw failed;
        } finally {
            input.enterRepeats("");
            input.enterWeight(advised);
            assertEquals(before, visible(driver, id("count_text")).getText());
        }
    }

    private void setUnits(AndroidDriver driver, String units) {
        visible(driver, id("bottom_navigation_more")).click();
        var wait = new WebDriverWait(driver,Duration.ofSeconds(8));
        wait.until(d -> !d.findElements(id("item_settings")).isEmpty()
                || !d.findElements(id("item_metrics")).isEmpty() || !d.findElements(id("item_language")).isEmpty());
        if (!driver.findElements(id("item_settings")).isEmpty()) visible(driver,id("item_settings")).click();
        wait.until(d -> !d.findElements(id("item_metrics")).isEmpty() || !d.findElements(id("item_language")).isEmpty());
        if (driver.findElements(id("item_metrics")).isEmpty()) {
            var size = driver.manage().window().getSize();
            driver.executeScript("mobile: scrollGesture", java.util.Map.of("left", size.width/5,
                    "top", size.height/3, "width", size.width/2, "height", size.height/2,
                    "direction", "up", "percent", 1.0));
        }
        visible(driver,id("item_metrics")).click();
        visible(driver,text(units)).click();
        visible(driver,text("lbs"));
        driver.navigate().back();
        visible(driver,id("bottom_navigation_trainings")).click();
        visible(driver,id("count_text"));
        if (driver.findElements(id("value")).isEmpty()) {
            var size = driver.manage().window().getSize();
            driver.executeScript("mobile: scrollGesture", java.util.Map.of("left", size.width/5,
                    "top", size.height/3, "width", size.width/2, "height", size.height/2,
                    "direction", "down", "percent", 0.6));
        }
        visible(driver,id("value"));
    }

    private void roundTrip() throws Exception {
        need("yes".equals(System.getenv("AW_UNITS")) && "yes".equals(System.getenv("AW_DRAFT")),
                "Opt in to changing and restoring units on a disposable draft");
        var driver = exercise();
        String before = visible(driver, id("count_text")).getText();
        String advised = visible(driver, id("value")).getText();
        need(before.startsWith("0/") && visible(driver, id("repeats")).getText().equals("Repeats"),
                "Use a fresh kg recommendation");
        assertTrue(MASS.matcher(advised).matches(), "Initial advice missing");
        visible(driver, text(advised + " kg"));
        need(Double.parseDouble(advised.replace(',', '.')) != 33.0, "Use a suggestion different from the draft");
        var input = new WorkoutExecutionPage(driver);
        try {
            input.enterWeight("33");
            assertEquals("33", visible(driver, id("value")).getText());
            String pounds;
            try {
                setUnits(driver,"lbs");
                pounds = visible(driver,id("value")).getText();
            } finally {
                if (!driver.findElements(id("bottom_navigation_trainings")).isEmpty()) setUnits(driver,"kg");
            }
            assertEquals(before, visible(driver,id("count_text")).getText());
            WeightDisplay.assertRoundTrip("33", pounds, visible(driver,id("value")).getText());
        } catch (AssertionError failed) {
            devices.captureBeforeRestore();
            throw failed;
        } finally {
            if (!driver.findElements(text(advised + " kg")).isEmpty()) input.enterWeight(advised);
        }
    }

    private void settings(AndroidDriver driver, String item) {
        visible(driver, id("bottom_navigation_more")).click();
        new WebDriverWait(driver, Duration.ofSeconds(8)).until(d ->
                !d.findElements(id("item_settings")).isEmpty() || !d.findElements(id("item_metrics")).isEmpty()
                        || !d.findElements(id("item_language")).isEmpty());
        if (!driver.findElements(id("item_settings")).isEmpty()) visible(driver,id("item_settings")).click();
        var size = driver.manage().window().getSize();
        new WebDriverWait(driver, Duration.ofSeconds(6)).until(d -> {
            if (!d.findElements(text(item)).isEmpty()) return true;
            driver.executeScript("mobile: scrollGesture", java.util.Map.of("left", size.width/5,
                    "top", size.height/3, "width", size.width/2, "height", size.height/2,
                    "direction", "down", "percent", 0.8));
            return false;
        });
    }

    private void switchTo(AndroidDriver driver, boolean enabled) {
        By option = text("AutoWeight");
        WebElement widget = visible(driver, option);
        assertEquals(1, driver.findElements(option).size());
        assertEquals("true", widget.getAttribute("checkable"));
        if (Boolean.toString(!enabled).equals(widget.getAttribute("checked"))) {
            widget.click();
        }
        new WebDriverWait(driver, Duration.ofSeconds(6)).until(d ->
                Boolean.toString(enabled).equals(d.findElement(option).getAttribute("checked")));
    }

    private void toggle() throws Exception {
        need("yes".equals(System.getenv("AW_TOGGLE")), "Opt in to changing and restoring AutoWeight");
        var driver = exercise();
        String count = visible(driver, id("count_text")).getText();
        need(count.startsWith("0/"), "Requires fresh test exercise");
        visible(driver, text("Recommended"));
        assertTrue(driver.findElements(id("switchSettingsItem")).isEmpty());
        settings(driver, "AutoWeight");
        try {
            need("true".equals(visible(driver, text("AutoWeight")).getAttribute("checked")),
                    "Open a subscribed profile with AutoWeight enabled");
            try {
                switchTo(driver, false);
                visible(driver, id("bottom_navigation_trainings")).click();
                assertEquals(count, visible(driver, id("count_text")).getText());
                new WebDriverWait(driver, Duration.ofSeconds(6)).until(
                        ExpectedConditions.invisibilityOfElementLocated(text("Recommended")));
            } finally {
                if (driver.findElements(text("AutoWeight")).isEmpty()) settings(driver, "AutoWeight");
                switchTo(driver, true);
            }
        } finally {
            visible(driver, id("bottom_navigation_trainings")).click();
        }
        visible(driver, text("Recommended"));
        assertEquals(count, visible(driver, id("count_text")).getText());
    }

    private void workout(boolean record, String plan, int... reps) throws Exception {
        boolean series = reps.length > 0;
        String exerciseName = series ? Devices.required("AW_K06_EXERCISE").strip() : "";
        if (series) need(exerciseName.toLowerCase(java.util.Locale.ROOT).contains("dumbbell"),
                "Select a standard dumbbell exercise from Chest");
        String sets = series ? "4" : "3";
        if (record) need("yes".equals(System.getenv("AW_RECORD")), "Opt in to creating training history");
        String program = Devices.required("AW_PROGRAM");
        need(program.startsWith("My programFO95") && program.matches("[A-Za-z0-9 ]+"),
                "Reserved QA program required");
        var driver = devices.phone();
        need(!driver.findElements(text(program)).isEmpty() && !driver.findElements(id("sort_text")).isEmpty(),
                "Open top of the test program day list");
        var days = new WorkoutDaysPage(driver);
        var editor = new WorkoutDayEditorPage(driver);
        String name = "FO95" + UUID.randomUUID().toString().substring(0, 7);
        days.addWorkoutDay();
        editor.enterWorkoutDayName(name);
        if (driver.isKeyboardShown()) driver.hideKeyboard();
        editor.openExerciseSelection();
        var exercises = new ExerciseSelectionPage(driver);
        if (series) {
            exercises.openChestExercises();
            // Match the checkbox of the nearest exercise row, independent of catalogue order.
            By byName = AppiumBy.androidUIAutomator("new UiScrollable(new UiSelector().scrollable(true))"
                    + ".setMaxSearchSwipes(10).scrollIntoView(new UiSelector().text(" + quoted(exerciseName) + "))");
            visible(driver, byName);
            String checkbox = "*[@resource-id='" + AndroidConfig.APP_PACKAGE + ":id/checkBoxSelected']";
            var checks = driver.findElements(By.xpath("//*[@text=" + quoted(exerciseName)
                    + "]/ancestor-or-self::*[descendant-or-self::"
                    + checkbox + "][1]/descendant-or-self::" + checkbox));
            assertEquals(1, checks.size(), "No unique checkbox for the named exercise");
            checks.get(0).click();
            exercises.addSelectedExercises();
        } else exercises.addFirstChestExercise();
        var title = visible(driver, id("tv_title"));
        if (series) assertEquals(exerciseName, title.getText(), "Wrong exercise selected");
        title.click();
        need(visible(driver, id("rbKg")).getText().equals("kg"), "Use English and kg");
        new ExerciseSettingsPage(driver).configureExercise(sets, "10", plan);
        assertTrue(visible(driver, id("tv_recom")).getText().matches(series ? "4x10x20 kg.*" : "3x10x1[,\\p{Zs}]?000 kg.*"), "Plan label lost magnitude");
        System.out.println("AutoWeight disposable test day: " + name);
        editor.saveWorkoutDay();
        visible(driver, id("tv_day"));
        scrollDayList(driver, name, "down");
        days.openWorkoutDay(name);
        var details = new WorkoutDayDetailsPage(driver);
        assertEquals(name, details.getWorkoutDayTitle());
        details.openWorkoutDayEditor();
        visible(driver, id("tv_title")).click();
        assertEquals(plan, visible(driver, id("etWeight")).getText().replaceFirst("^1\\p{Zs}000$", "1000"));
        driver.navigate().back();
        visible(driver, id("et_name"));
        driver.navigate().back();
        visible(driver, id("day_title"));
        if (record) recordWorkout(driver, name, details, reps);
        else driver.navigate().back();
        visible(driver, id("tv_day"));
        scrollDayList(driver, program, "up");
    }

    /** New days are appended. Recheck the target after a multi-page scroll on long QA plans. */
    private void scrollDayList(AndroidDriver driver, String label, String direction) {
        var size = driver.manage().window().getSize();
        var gesture = java.util.Map.of("left", size.width/5, "top", size.height/3,
                "width", size.width/2, "height", size.height/2, "direction", direction, "percent", 3.0);
        new WebDriverWait(driver, Duration.ofSeconds(90), Duration.ofMillis(150)).until(d -> {
            if (!d.findElements(text(label)).isEmpty()) return true;
            driver.executeScript("mobile: scrollGesture", gesture);
            return false;
        });
    }

    private void recordWorkout(AndroidDriver driver, String name, WorkoutDayDetailsPage day, int[] reps) {
        assertEquals(name, day.getWorkoutDayTitle());
        day.beginWorkout();
        var wait = new WebDriverWait(driver, Duration.ofSeconds(18));
        wait.until(d -> {
            if (driver.getCurrentPackage().endsWith("permissioncontroller")) {
                driver.navigate().back();
                return false;
            }
            if (!d.findElements(id("btn_begin")).isEmpty()) d.findElement(id("btn_begin")).click();
            return !d.findElements(id("count_text")).isEmpty();
        });
        assertEquals(reps.length == 0 ? "0/3" : "0/4", visible(driver, id("count_text")).getText());
        var size = driver.manage().window().getSize();
        var scroll = java.util.Map.of("left", size.width/5, "top", size.height/3,
                "width", size.width/2, "height", size.height/2, "direction", "down", "percent", 0.6);
        driver.executeScript("mobile: scrollGesture", scroll);
        var page = new WorkoutExecutionPage(driver);
        if (reps.length == 0) recordThousand(driver, page, wait, scroll);
        else series(driver, page, wait, reps);
        driver.navigate().back();
        assertEquals(name, day.getWorkoutDayTitle());
        visible(driver, id("finish_button")).click();
        page.finishWorkout();
        var report = new WorkoutReportPage(driver);
        assertEquals(name, report.getWorkoutDayName());
        driver.navigate().back();
        wait.until(d -> !d.findElements(id("day_title")).isEmpty() || !d.findElements(id("tv_day")).isEmpty());
        if (!driver.findElements(id("day_title")).isEmpty()) driver.navigate().back();
    }

    private void recordThousand(AndroidDriver driver, WorkoutExecutionPage page, WebDriverWait wait,
                                 java.util.Map<String, ?> scroll) {
        page.enterWeight("1000");
        page.enterRepeats("10");
        assertTrue(visible(driver, id("value")).getText().matches("1\\p{Zs}?000"), "Expected 1000 kg");
        assertEquals("10", visible(driver, id("repeats")).getText());
        page.addSet();
        wait.until(ExpectedConditions.textToBe(id("count_text"), "1/3"));
        driver.executeScript("mobile: scrollGesture", scroll);
        WebElement row = visible(driver, id("tv_info"));
        assertTrue(row.getText().matches("1[,\\p{Zs}]?000 kg x 10 reps"), "Unexpected recorded set");
        driver.executeScript("mobile: longClickGesture", java.util.Map.of("elementId",
                ((org.openqa.selenium.remote.RemoteWebElement)row).getId()));
        visible(driver, text("Edit")).click();
        visible(driver, text("Set editing"));
        assertTrue(visible(driver, id("value")).getText().matches("1\\p{Zs}?000"), "Expected 1000 kg");
        visible(driver, id("cancel")).click();
        visible(driver, id("count_text"));
    }

    private void series(AndroidDriver driver, WorkoutExecutionPage page, WebDriverWait wait, int[] reps) {
        String offered = visible(driver, id("value")).getText();
        assertTrue(MASS.matcher(offered).matches(), "Missing initial weight");
        visible(driver, text("Recommended"));
        visible(driver, text(offered + " kg"));
        double initial = Double.parseDouble(offered.replace(',', '.'));
        need(initial >= 10 && initial <= 40, "Choose a prepared day away from equipment limits");
        assertEquals(0.0, initial % 2, 0.0001, "Off the standard dumbbell grid");
        for (int i = 0; i < reps.length; i++) {
            assertEquals(offered, visible(driver, id("value")).getText(), "Changed before a missed rep");
            page.enterRepeats(String.valueOf(reps[i]));
            assertEquals(offered, visible(driver, id("value")).getText(), "Unexpected weight before add");
            page.addSet();
            wait.until(ExpectedConditions.textToBe(id("count_text"), (i+1) + "/4"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(id("timer_start_click")));
            String fact = offered + " kg x " + reps[i] + " reps";
            wait.until(ExpectedConditions.textToBe(id("tv_info"), fact));
            if (i + 1 < reps.length) {
                visible(driver, id("timer_start_click")).click();
                wait.until(ExpectedConditions.invisibilityOfElementLocated(id("timer_start_click")));
            }
        }
        // Verify the visible explanation has caught up with this set before reading the decision.
        visible(driver, text("Recommended")).click();
        visible(driver, text("Why this weight"));
        String last = reps[reps.length - 1] + " of 10";
        assertTrue(driver.getPageSource().contains(last), "Missing last repetition count");
        driver.navigate().back();
        double next = Double.parseDouble(visible(driver, id("value")).getText().replace(',', '.'));
        assertNextDumbbell(initial, reps, next);
    }

    // K06 only: the five prepared 4x10 series, standard dumbbells in kg (§6.4 and §6.11).
    static void assertNextDumbbell(double initial, int[] reps, double next) {
        int threshold = switch (reps.length) {
            case 1 -> 9;
            case 2 -> 8;
            case 3 -> 7;
            default -> throw new IllegalArgumentException("Unspecified K06 series");
        };
        boolean drop = reps[reps.length - 1] <= threshold;
        double step = initial == 10 ? 1 : 2;
        assertEquals(drop ? initial - step : initial, next, 0.005, "Wrong next dumbbell weight");
    }
}
