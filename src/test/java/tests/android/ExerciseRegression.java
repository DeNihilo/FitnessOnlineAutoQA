package tests.android;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.remote.RemoteWebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ExerciseRegression extends ExerciseSession {
    @Test
    @Order(17)
    void g01Cancel() throws Exception {
        required("CONTROL_SET");
        required("CONTROL_TIME");
        day("B");
        begin();
        other("A", SQUAT);
        history();
        String original = required("CONTROL_SET");
        if (!rows().contains(original)) swipeUp();
        WebElement control = historyRow(original);
        String time = control.findElement(id("tv_time")).getText();
        assertEquals(required("CONTROL_TIME"), time);
        String modified = original.replaceFirst("^.*? kg", "99 kg");
        assertFalse(rows().contains(modified));
        assertFalse(rows().contains("41 kg x 3 reps"));
        shot("old");
        video();
        hold(control);
        click("Edit");
        page.enterWeight("99");
        eq("value", "99");
        tap("save");
        conflict("CANCEL");
        crossSet("41", "3");
        back();
        open(SQUAT);
        history();
        if (!rows().contains(original) && !rows().contains(modified)) swipeUp();
        shot("reopened");
        List<String> recorded = rows();
        try {
            assertAll(
                    () ->
                            assertTrue(
                                    recorded.contains(original),
                                    "Missing " + original + " at " + time + " in " + recorded),
                    () -> assertEquals(1, recorded.stream().filter(original::equals).count()),
                    () -> {
                        if (recorded.contains(original))
                            assertEquals(
                                    time,
                                    historyRow(original).findElement(id("tv_time")).getText());
                    },
                    () ->
                            assertEquals(
                                    1, recorded.stream().filter("41 kg x 3 reps"::equals).count()),
                    () -> assertFalse(recorded.contains(modified)));
        } finally {
            returnToActive("B");
        }
    }

    @Test
    @Order(40)
    void g02Chart() throws Exception {
        route("tv_action", "43", "13");
    }

    @Test
    @Order(2)
    void g02Info() throws Exception {
        route("exercise_info", "37", "7");
    }

    @Test
    @Order(3)
    void g02Tab() throws Exception {
        route("bottom_navigation_feed", "38", "8");
    }

    @Test
    @Order(4)
    void g03Rest() throws Exception {
        draft("39", "9");
        String start = el("timer_text").getText();
        assertTrue(List.of("1:00", "2:00").contains(start));
        boolean increase = start.equals("1:00");
        String target = increase ? "2:00" : "1:00";
        shot("before");
        tap("progress_timer");
        WebElement minute = get(text(increase ? "1.0" : "2.0"));
        Rectangle rect = minute.getRect();
        d.executeScript(
                "mobile: dragGesture",
                Map.of(
                        "elementId",
                        ((RemoteWebElement) minute).getId(),
                        "endX",
                        rect.x + rect.width / 2,
                        "endY",
                        rect.y
                                + rect.height / 2
                                - (increase ? 1 : -1) * d.manage().window().getSize().width / 11,
                        "speed",
                        210));
        get(text(increase ? "2.0" : "1.0"));
        shot("picker");
        click("SAVE");
        get(text(target));
        shot("saved");
        String w = el("value").getText(), r = el("repeats").getText();
        back();
        open(SQUAT);
        shot("reopened");
        try {
            assertAll(
                    () -> eq("timer_text", target),
                    () -> assertEquals("39", w),
                    () -> assertEquals("9", r));
        } finally {
            days();
        }
    }

    @Test
    @Order(6)
    void g04Stop() throws Exception {
        five(true);
    }

    @Test
    @Order(7)
    void g04Zero() throws Exception {
        five(false);
    }

    @Test
    @Tag("prepared")
    void g05EditPage() throws Exception {
        String old = required("OLDEST");
        String boundary = required("ROW21");
        String top = required("EDIT_SET");
        String changed = required("EDIT_RESULT");
        int total = Integer.parseInt(required("TOTAL"));
        required("WEIGHT");
        assumeTrue(
                total > 20 && !changed.equals(top), "Independent list of >20 unique rows required");
        get(text(SQUAT));
        video();
        assertFalse(has(text(old)));
        hold(historyRow(top));
        click("Edit");
        page.enterWeight(required("WEIGHT"));
        tap("save");
        if (!has(text(changed))) swipeUp();
        get(text(changed));
        shot("edited");
        List<String> seen = collectHistory(boundary, old);
        assertAll(
                () -> assertEquals(total, seen.size()),
                () -> assertEquals(total, seen.stream().distinct().count()),
                () -> assertEquals(1, seen.stream().filter(changed::equals).count()),
                () -> assertFalse(seen.contains(top)),
                () ->
                        assertTrue(
                                seen.size() > 20 && boundary.equals(seen.get(20)),
                                "Missing 21st set " + boundary),
                () -> assertEquals(old, seen.get(seen.size() - 1)));
    }

    private List<String> collectHistory(String boundary, String old) throws Exception {
        List<String> seen = new java.util.ArrayList<>();
        Dimension s = d.manage().window().getSize();
        for (int i = 0; i < 60; i++) {
            List<String> visible = rows();
            assertFalse(visible.isEmpty(), "History vanished");
            int overlap = Math.min(visible.size(), seen.size());
            while (overlap > 0
                    && !visible.subList(0, overlap)
                            .equals(seen.subList(seen.size() - overlap, seen.size()))) overlap--;
            if (!seen.isEmpty()) assertTrue(overlap > 0, "No overlap between history frames");
            seen.addAll(visible.subList(overlap, visible.size()));
            if (visible.contains(boundary)) shot("boundary");
            if (visible.contains(old)) break;
            if (overlap == visible.size() && i > 0) {
                String tail = visible.get(visible.size() - 1);
                long deadline = System.nanoTime() + Duration.ofSeconds(6).toNanos();
                while (System.nanoTime() < deadline
                        && rows().contains(tail)
                        && rows().equals(visible)) {
                    Thread.sleep(250);
                }
                if (rows().equals(visible)) break;
                continue;
            }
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
                            0.22,
                            "speed",
                            600));
        }
        shot("last");
        Files.write(out.resolve(name + "-rows.txt"), seen);
        return seen;
    }

    @Test
    @Tag("prepared")
    void g06Reconnect() throws Exception {
        get(text(SQUAT));
        String boundary = required("ROW21"), last = required("OLDEST");
        assertNotEquals(boundary, last);
        int total = Integer.parseInt(required("TOTAL"));
        assumeTrue(total > 21, "Distinct boundary and oldest rows required");
        assertFalse(has(text(boundary)));
        video();
        Dimension screen = d.manage().window().getSize();
        for (int i = 0; i < 8 && rows().isEmpty(); i++) {
            d.executeScript(
                    "mobile: scrollGesture",
                    Map.of(
                            "left", 20,
                            "top", screen.height / 2,
                            "width", screen.width - 40,
                            "height", screen.height / 3,
                            "direction", "down",
                            "percent", 0.4,
                            "speed", 600));
        }
        List<String> seen = collectHistory(boundary, last);
        assertAll(
                () -> assertEquals(total, seen.size()),
                () -> assertEquals(total, seen.stream().distinct().count()),
                () -> assertTrue(seen.size() > 20 && boundary.equals(seen.get(20)),
                        "Missing 21st set " + boundary),
                () -> assertEquals(last, seen.get(seen.size() - 1)));
    }

    @Test
    @Tag("prepared")
    void g07Offline() throws Exception {
        get(text("Air squats"));
        String old = required("OLDEST"), fresh = required("FRESH");
        assertNotEquals(old, fresh);
        unique(fresh);
        assertFalse(has(text(old)));
        long restored = Long.parseLong(required("RESTORED_MS"));
        long wait = restored + 30000 - System.currentTimeMillis();
        assumeTrue(wait > 0 && wait <= 30000, "Supply actual restoration epoch in ms");
        Thread.sleep(wait);
        shot("after30");
        unique(fresh);
        unique(old);
    }

    @Test
    @Tag("prepared")
    void g08Loading() throws Exception {
        String row = required("ROW21");
        assertFalse(has(text(row)));
        video();
        swipeUp();
        get(text(row));
        unique(row);
    }

    @Test
    @Order(8)
    void g09Switch() throws Exception {
        timer(SIDE);
        eq("timer_description", "Side 1");
        try {
            zero();
            eq("timer_description", "Side 2");
            shot("second");
            back();
            open(PLANK);
            timed(2200);
            assertTrue(Integer.parseInt(el("value").getText()) >= 2);
            shot("neighbor");
            back();
            open(SIDE);
            eq("timer_description", "Side 2");
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Order(9)
    void g10Label() throws Exception {
        timer(SIDE);
        eq("timer_description", "Side 1");
        try {
            zero();
            eq("timer_description", "Side 2");
            zero();
            shot("label");
            String label = el("timer_description").getText();
            if (label.equals("Rest")) {
                shot("autoSet");
                tap("timer_start_click");
                get(text("START"));
                shot("afterRest");
            }
            timed(2100);
            eq("timer_description", "Side 2");
            assumeTrue(
                    !label.equals("Rest"),
                    "App automatically saved the set before the label could be checked");
            assertEquals("Side 1", label);
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Tag("prepared")
    void g11Upgrade() throws Exception {
        verifyUpgrade();
        get(text(SIDE));
        eq("timer_description", "Side 2");
    }

    @Test
    @Tag("prepared")
    void g12Upgrade() throws Exception {
        verifyUpgrade();
        get(text("Plié dumbbell squat"));
        eq("timer_description", "Rest");
        String[] parts = el("timer_text").getText().split(":");
        int seconds = Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        long expected =
                Long.parseLong(required("END_MS")) / 1000 - System.currentTimeMillis() / 1000;
        assumeTrue(expected > 0 && expected < 300, "Rest must still be active");
        assertEquals(expected, seconds, 3);
        assertNotEquals("Begin", el("begin_timer").getText());
    }

    @Test
    @Order(10)
    void g13Report() throws Exception {
        int before = calendar("before");
        listFromCalendar();
        day("A");
        eq("circle_progress_bar_value", "0%");
        assertFalse(has(id("progress_value")));
        shot("empty");
        begin();
        other("C", HACK);
        int prior = Integer.parseInt(el("count_text").getText());
        video();
        crossSet("60", "5");
        shot("accepted");
        tap("begin_timer");
        click("YES");
        new WebDriverWait(d, Duration.ofSeconds(10))
                .until(
                        x ->
                                has(text("WORKOUT RESULTS"))
                                        || has(text("Begin"))
                                        || has(id("begin_button")));
        ownedDay = null;
        boolean report = has(text("WORKOUT RESULTS"));
        shot("finish");
        if (report) back();
        if (has(id("timer_text"))) back();
        if (has(id("day_title"))) back();
        tap("tab_training_trainings");
        get(text(course));
        int after = calendar("after");
        listFromCalendar();
        day("A");
        String progress = el("circle_progress_bar_value").getText();
        boolean clean = !has(id("progress_value"));
        shot("dayA");
        back();
        day("C");
        open(HACK);
        swipeUp();
        int current = Integer.parseInt(el("count_text").getText());
        List<String> sets = rows();
        shot("dayC");
        days();
        assertAll(
                () -> assertFalse(report, "Unexpected results screen"),
                () -> assertEquals(before, after, "Calendar entries"),
                () -> assertEquals("0%", progress),
                () -> assertTrue(clean, "Day A acquired sets"),
                () -> assertEquals(prior + 1, current),
                () -> assertEquals("60 kg x 5 reps", sets.get(0)));
    }

    @Test
    @Order(15)
    void g14Back() throws Exception {
        day("A");
        begin();
        other("B", SMITH);
        eq("timer_description", "Rest");
        String initial = el("timer_text").getText();
        video();
        crossSet("32", "7");
        new WebDriverWait(d, Duration.ofSeconds(5))
                .until(x -> !initial.equals(el("timer_text").getText()));
        tap("bottom_navigation_feed");
        d.openNotifications();
        By target =
                By.xpath(
                        "//*[contains(@text,'"
                                + SMITH
                                + "') or contains(@text,'Plié dumbbell squat')]");
        WebElement notice = get(target);
        String advertised = notice.getText();
        System.out.println("Advertised during rest: " + advertised);
        Files.write(
                out.resolve(name + "-advertised.png"), notice.getScreenshotAs(OutputType.BYTES));
        get(target).click();
        el("timer_text");
        String opened = has(text(SMITH)) ? SMITH : get(text("Plié dumbbell squat")).getText();
        System.out.println("Opened during rest: " + opened);
        assertTrue(has(id("timer_start_click")), "Rest ended before tap");
        shot("destination");
        back();
        String actual = el("day_title").getText();
        shot("afterBack");
        try {
            assertAll(
                    () -> assertEquals("R24B", actual),
                    () ->
                            assertTrue(
                                    advertised.endsWith(opened),
                                    "Notification named " + advertised + " but opened " + opened));
        } finally {
            returnToActive("A");
        }
    }

    @Test
    @Order(16)
    void g15Target() throws Exception {
        day("A");
        begin();
        open(AIR);
        eq("count_text", "0/3");
        shot("empty");
        page.enterRepeats("17");
        page.addSet();
        get(text("1/3"));
        back();
        open(SQUAT);
        String initial = el("timer_text").getText();
        page.recordSet("39", "7");
        restEnd(initial);
        back();
        open(AIR);
        eq("count_text", "1/3");
        video();
        history();
        String only = rows().get(0);
        assertTrue(only.startsWith("17 "));
        shot("only");
        hold(historyRow(only));
        click("Delete");
        if (has(text("YES"))) click("YES");
        else if (has(text("DELETE"))) click("DELETE");
        get(text("0/3"));
        assertFalse(rows().contains(only));
        shot("deleted");
        tap("bottom_navigation_feed");
        notification(AIR, "Active workout", "notice", true);
        shot("card");
        try {
            eq("count_text", "0/3");
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Order(14)
    void g16Phases() throws Exception {
        day("A");
        begin();
        open(SQUAT);
        String initial = el("timer_text").getText();
        eq("count_text", "0/3");
        try {
            video();
            notification("Active workout", "Active workout", "before", false);
            page.recordSet("36", "8");
            get(text("1/3"));
            shot("set");
            notification("1/3 " + SQUAT, "Rest", "rest", false);
            restEnd(initial);
            notification("1/3 " + SQUAT, "Active workout", "after", false);
            if (!has(id("tv_info")))
                d.executeScript(
                        "mobile: scrollGesture",
                        Map.of(
                                "left",
                                20,
                                "top",
                                d.manage().window().getSize().height / 2,
                                "width",
                                d.manage().window().getSize().width - 40,
                                "height",
                                d.manage().window().getSize().height / 3,
                                "direction",
                                "down",
                                "percent",
                                0.30,
                                "speed",
                                600));
            el("tv_info");
            shot("control");
            assertTrue(rows().get(0).contains("36 kg"));
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Tag("prepared")
    void g17Restart() throws Exception {
        video();
        click(required("RESTART"));
        WebElement message = get(By.id("android:id/message"));
        shot("first");
        String first = message.getText();
        get(By.id("android:id/button2")).click();
        get(id("begin_timer"));
        assertNotEquals("Begin", el("begin_timer").getText());
        assertEquals(required("FINISH_PROMPT"), first);
    }

    @Test
    @Tag("prepared")
    void g18Warning() throws Exception {
        get(text(SQUAT));
        eq("count_text", "0/3");
        assertNotEquals("Begin", el("begin_timer").getText());
        int warnings = 0;
        String prompt = required("WARNING");
        for (int count = 1; count <= 2; count++) {
            page.recordSet("40", "1");
            String expected = count + "/3";
            new WebDriverWait(d, Duration.ofSeconds(6))
                    .until(x -> has(text(prompt)) || has(text(expected)));
            if (has(text(prompt))) {
                warnings++;
                shot("warn" + count);
                get(By.id("android:id/button1")).click();
                long deadline = System.nanoTime() + Duration.ofSeconds(4).toNanos();
                while (!has(text(expected)) && System.nanoTime() < deadline) Thread.sleep(150);
                if (!has(text(expected)) && el("count_text").getText().equals((count - 1) + "/3")) {
                    eq("repeats", "1");
                    page.addSet();
                }
            }
            get(text(expected));
            eq("count_text", expected);
            assertEquals(1, warnings);
        }
    }

    @Test
    @Tag("prepared")
    void g19History() throws Exception {
        video();
        tap("left_action");
        get(text("History"));
        String date = required("DATE");
        assumeTrue(
                java.time.LocalDate.parse(
                                date,
                                java.time.format.DateTimeFormatter.ofPattern(
                                        "EEE, dd/MM/yyyy", java.util.Locale.ENGLISH))
                        .isBefore(java.time.LocalDate.now()),
                "Must use a previous date");
        eq("tv_day", date);
        unique(required("EXERCISE"));
        shot("date");
        click(required("EXERCISE"));
        get(text(required("EXERCISE")));
        get(text("HISTORY"));
        shot("header");
        try {
            assertTrue(
                    d.findElements(id("title")).stream()
                            .anyMatch(t -> t.getText().equals(required("GROUP"))),
                    "Expected muscle group in header");
        } finally {
            back();
            get(text("History"));
            back();
        }
    }

    @Test
    @Order(13)
    void g20Dot() throws Exception {
        day("A");
        begin();
        open(SQUAT);
        page.enterWeight(".");
        page.enterRepeats("10");
        eq("value", ".");
        eq("repeats", "10");
        eq("count_text", "0/3");
        video();
        shot("dot");
        try {
            page.addSet();
            shot("response");
            new WebDriverWait(d, Duration.ofSeconds(6))
                    .until(
                            x ->
                                    has(text("1/3"))
                                            || has(By.id("android:id/message"))
                                            || has(contains("Error occurred"))
                                            || has(By.className("android.widget.Toast")));
            shot("validation");
            String count = el("count_text").getText();
            back();
            open(SQUAT);
            swipeUp();
            shot("reopened");
            assertEquals("1/3", count, "No set after decimal point. History " + rows());
            eq("count_text", "1/3");
            el("tv_info");
            shot("history");
            assertTrue(rows().get(0).matches("10 (reps?|repeats?)\\.?"), rows().toString());
        } finally {
            if (has(By.id("android:id/message"))) back();
            finishOwnDay();
        }
    }

    @Test
    @Order(12)
    void g21Average() throws Exception {
        timer(SIDE);
        eq("timer_description", "Side 1");
        try {
            int previous = Integer.parseInt(el("count_text").getText().split("/")[0]);
            assumeTrue(previous < 2, "Need a spare set");
            double first = timed(6050);
            eq("timer_description", "Side 2");
            shot("half");
            double second = timed(14050);
            assumeTrue(
                    first >= 6 && first < 6.5 && second >= 14 && second < 14.5,
                    "Review measured intervals");
            String field = el("value").getText();
            shot("field");
            page.addSet();
            get(text((previous + 1) + "/3"));
            history();
            shot("history");
            assertAll(() -> assertEquals("10", field), () -> assertEquals("10 sec", rows().get(0)));
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Order(5)
    void g22Quick() throws Exception {
        timer(PLANK);
        eq("value", "Seconds");
        try {
            assertTrue(timed(280) < 1);
            eq("value", "1");
        } finally {
            finishOwnDay();
        }
    }

    @Test
    @Tag("prepared")
    void g23Restart() {
        assertEquals(PKG, d.getCurrentPackage());
        get(text(required("PROGRAM")));
        assertNotEquals(required("PREVIOUS_PROGRESS"), required("RESET_PROGRESS"));
        eq("circle_progress_bar_value", required("RESET_PROGRESS"));
    }

    @Test
    @Order(1)
    void g24Pyramid() throws Exception {
        day("C");
        eq("tv_title", SQUAT);
        assertEquals("12-10-8-6", el("tv_recom").getText().replaceAll("[\\s\\u00a0]", ""));
        get(text("Narrow stance hack squat"));
        shot("pair");
        for (int i = 0; i < 2; i++) {
            open(SQUAT);
            shot("card" + i);
            eq("count_text", "0/4");
            eq("timer_text", "2:00");
            eq("timer_description", "Rest");
            back();
            el("day_title");
        }
        days();
    }

    @Test
    @Tag("prepared")
    void aw04Replacement() {
        eq("circle_progress_bar_value", required("MASTER_PERCENT"));
    }

    @Test
    @Tag("prepared")
    void aw05Access() {
        get(text(required("DAY"))).click();
        eq("day_title", required("DAY"));
        assertTrue(el("begin_button").isEnabled());
    }

    @Test
    @Tag("prepared")
    void aw15Cycle() throws Exception {
        assumeTrue(
                course.equals(required("RESET_COURSE")),
                "Explicitly authorize this disposable course");
        get(text(course));
        assumeTrue(!has(id("begin_timer")), "Active workout");
        day("A");
        assertNotEquals("0%", el("circle_progress_bar_value").getText());
        shot("beforeReset");
        tap("reset_progress_button");
        get(contains("progress of the day"));
        click("YES");
        get(text("0%"));
        eq("circle_progress_bar_value", "0%");
        shot("dayReset");
        days();
        get(text(course));
        click("RESET PROGRESS");
        get(text("Reset progress in all training days?"));
        shot("confirmation");
        click("Yes");
        get(text(course));
        day("A");
        eq("circle_progress_bar_value", "0%");
        assertFalse(has(id("progress_value")));
        shot("courseReset");
        days();
    }

    @Test
    @Tag("prepared")
    void aw15Reset() {
        eq("day_title", required("DAY"));
        eq("circle_progress_bar_value", "0%");
    }

    @Test
    @Tag("prepared")
    void aw16Atomic() {
        get(text(required("ERROR_TEXT")));
        assertFalse(has(text(required("NEW_SET"))));
        unique(required("OLD_SET"));
        eq("count_text", required("OLD_COUNT"));
    }

    @Test
    @Tag("prepared")
    void aw17Duplicate() throws Exception {
        String exact = required("END_NOTIFICATION");
        boolean observed = false;
        for (int i = 0; i < 10; i++) {
            d.openNotifications();
            try {
                get(By.xpath("//*[contains(@resource-id,'expandableNotificationRow')]"));
                int alerts = d.findElements(text(exact)).size();
                observed |= alerts > 0;
                assertTrue(alerts <= 1, "Duplicate rest alert");
            } finally {
                back();
            }
            Thread.sleep(1000);
        }
        assumeTrue(observed, "No visible end-of-rest notification");
    }

    @Test
    @Tag("prepared")
    void aw18Rapid() throws Exception {
        get(text(PLANK));
        eq("timer_text", "START");
        assertNotEquals("Begin", el("begin_timer").getText());
        video();
        for (int i = 0; i < 5; i++) {
            fill("value", "");
            eq("value", "Seconds");
            double elapsed = timed(300);
            System.out.println("cycle " + i + " took " + elapsed);
            assertTrue(Integer.parseInt(el("value").getText()) >= 1);
        }
    }

    @Test
    @Tag("prepared")
    void f13Switch() {
        get(text(required("FROM")));
        assertNotEquals(required("FROM"), required("TO"));
        new WebDriverWait(d, Duration.ofSeconds(60))
                .until(x -> has(text(required("TO"))) && has(id("add")));
        assertFalse(has(text(required("FROM"))));
    }

    @Test
    @Tag("prepared")
    void f18MissingCourse() {
        unique(required("OLD_SET"));
        assertFalse(has(text(required("EDITED_SET"))));
        get(text(required("ERROR_TEXT")));
    }

    @Test
    @Tag("prepared")
    void offlineSheet() {
        get(text("Rest time"));
        click("SAVE");
        get(text(required("ERROR_TEXT")));
        back();
        eq("timer_text", required("ORIGINAL"));
    }

    @Test
    @Tag("prepared")
    void seedHistory() throws Exception {
        // Manually prepare an isolated day with a large set target and no rest.
        get(text(SQUAT));
        String[] parts = el("count_text").getText().split("/");
        int start = Integer.parseInt(parts[0]), goal = Integer.parseInt(parts[1]);
        int amount = Integer.parseInt(required("SEED_COUNT"));
        int first = Integer.parseInt(required("SEED_KG"));
        assertTrue(first >= 10 && first + amount < 99);
        assumeTrue(
                amount > 0 && amount <= 25 && start + amount < goal,
                "Insufficient fixture capacity");
        assertNotEquals("Begin", el("begin_timer").getText());
        for (int i = 0; i < amount; i++) {
            eq("count_text", (start + i) + "/" + goal);
            page.enterWeight(Integer.toString(first + i));
            page.enterRepeats("4");
            page.addSet();
            get(text((start + i + 1) + "/" + goal));
            if (!has(id("value"))) swipeUp();
            System.out.println("Fixture row " + (i + 1) + " recorded");
        }
        eq("count_text", (start + amount) + "/" + goal);
        String newest = (first + amount - 1) + " kg x 4 reps";
        if (!has(text(newest))) {
            d.executeScript(
                    "mobile: scrollGesture",
                    Map.of(
                            "left",
                            20,
                            "top",
                            d.manage().window().getSize().height / 2,
                            "width",
                            d.manage().window().getSize().width - 40,
                            "height",
                            d.manage().window().getSize().height / 3,
                            "direction",
                            "down",
                            "percent",
                            0.30,
                            "speed",
                            600));
        }
        get(text(newest));
        assertEquals(newest, rows().get(0));
    }

    @Test
    @Tag("prepared")
    void slowDelete() {
        unique(required("CONTROL"));
        String removed = required("DELETED");
        new WebDriverWait(d, Duration.ofSeconds(35))
                .until(
                        x -> {
                            assertFalse(has(text(removed)), "Deleted set returned");
                            return has(text(required("SYNC_COMPLETE")));
                        });
        unique(required("CONTROL"));
        assertFalse(has(text(removed)));
    }
}
