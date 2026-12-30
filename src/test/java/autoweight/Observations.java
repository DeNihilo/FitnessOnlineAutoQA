package autoweight;

import org.opentest4j.TestAbortedException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Assertions on time-ordered, redacted field exports. These never drive a device. */
final class Observations {
    private String read(String name) throws Exception {
        var path = Path.of(Devices.required("AW_OBSERVATIONS"), name + ".txt");
        if (!Files.isRegularFile(path)) throw new TestAbortedException("Missing observation " + name);
        return Files.readString(path).replace('\u00a0', ' ');
    }

    private String field(String frame, String name) throws Exception {
        var match = Pattern.compile("(?m)^\\d+,\\d+ " + name + " (.+?)\\*?$").matcher(read(frame));
        assertTrue(match.find(), frame + " missing " + name);
        return match.group(1);
    }

    private void contains(String frame, String... values) throws Exception {
        String data = read(frame);
        for (String value : values) assertTrue(data.contains(value), frame + " missing " + value);
    }

    // Match the recommendation label itself, never a suffix, plan or completed set.
    static void assertAdviceLabel(String data, String kg) {
        Pattern label = Pattern.compile("^\\d+,\\d+ (?:[^ ]*) " + Pattern.quote(kg) + " kg\\*?$");
        assertTrue(data.lines().anyMatch(line -> label.matcher(line).matches()),
                "Missing standalone recommendation of " + kg + " kg");
    }

    private int restSeconds(String frame) throws Exception {
        String[] time = field(frame, "timer_text").split(":");
        assertEquals(2, time.length, frame);
        return 60 * Integer.parseInt(time[0]) + Integer.parseInt(time[1]);
    }

    private void thousand(String frame, String name) throws Exception {
        assertTrue(field(frame,name).matches("1\\p{Zs}?000"),frame + " lost magnitude");
    }

    private void thousandSteps(String frame) throws Exception {
        assertEquals(4,read(frame).lines()
                .filter(line -> line.matches("\\d+,\\d+  1\\p{Zs}?000\\*")).count(),frame);
    }

    private void adjustment(String frame, int[] reps, int initial, int next) throws Exception {
        String prefix = frame.substring(0, frame.length() - 1);
        for (int i = 1; i <= reps.length; i++) {
            String step = prefix + i;
            assertEquals(i + "/4", field(step, "count_text"));
            assertEquals(initial + " kg x " + reps[i-1] + " reps", field(step, "tv_info"));
        }
        assertEquals(String.valueOf(next), field(frame, "value"));
        contains(frame, "  " + next + " kg\n", "  Recommended");
        contains(prefix + "mid", "  " + next + " kg\n", "How we worked it out");
    }

    /** Sample the chip background around its exported label, excluding the white glyphs. */
    private void chip(String frame, String symbol) throws Exception {
        Path png = Path.of(Devices.required("AW_OBSERVATIONS"), frame + ".png");
        if (!Files.isRegularFile(png)) throw new TestAbortedException("Missing advice screenshot");
        var point = Pattern.compile("(?m)^(\\d+),(\\d+)  " + symbol).matcher(read(frame));
        assertTrue(point.find(), "Missing change indicator");
        var image = javax.imageio.ImageIO.read(png.toFile());
        int x = Integer.parseInt(point.group(1)), y = Integer.parseInt(point.group(2));
        int radius = image.getWidth() / 64;
        var colors = new java.util.HashMap<Integer,Integer>();
        for (int i = x-radius; i <= x+radius; i++) {
            for (int j = y-radius; j <= y+radius; j++) {
                int rgb = image.getRGB(i,j);
                colors.merge(rgb, 1, Integer::sum);
            }
        }
        var mode = new java.awt.Color(java.util.Collections.max(colors.entrySet(),
                java.util.Map.Entry.comparingByValue()).getKey());
        int r = mode.getRed(), g = mode.getGreen(), b = mode.getBlue();
        String actual = frame + " " + symbol + " rgb(" + r + "," + g + "," + b + ")";
        switch (symbol) {
            case "↑" -> assertTrue(g > r + 20 && b > r + 20, actual);
            case "↓" -> assertTrue(r > g + 20 && r > b + 10, actual);
            case "=" -> assertTrue(Math.abs(g-r) < 20 && Math.abs(b-r) < 20, actual);
            default -> fail("Unsupported indicator");
        }
    }

    void register(AutoWeightSuite s) {
        s.check("history","H12.dayReset","Reset a disposable day and keep the three recorded sets in history", () -> {
            ordered("offMixFirst3","offMixedresult","ResetDay33","ResetDialog33","ResetAfter33","ResetHist33");
            for (String name : new String[]{"ResetDay33","ResetAfter33"}) {
                contains(name,"day_title QAmix","day_desc 33 workout day","tv_title Machine incline chest press");
            }
            contains("ResetDay33","circle_progress_bar_value 100%","reset_progress_button RESET PROGRESS");
            contains("ResetDialog33","reset the progress of the day?");
            contains("ResetAfter33","circle_progress_bar_value 0%","begin_button BEGIN WORKOUT");
            contains("ResetHist33","title Machine incline chest press","count_text 0/3","tv_title HISTORY");
            assertEquals(3,read("ResetHist33").lines().filter(line -> line.endsWith("tv_info 15 kg x 8 reps")).count());
        });
        for (String locale : new String[]{"ru","de","fr"}) {
            for (String type : new String[]{"L","P"}) {
                s.check("history","F05.local."+locale+"."+type,"Keep 1000 in the saved plan and the reopened set editor", () -> {
                    String prefix = "fmt"+locale;
                    boolean linear = type.equals("L");
                    String edit = prefix+"edit"+(linear ? "0" : "1");
                    String verify = prefix+"verify"+(linear ? "0" : "1");
                    String set = prefix+type;
                    ordered(edit,verify,set+"in",set+"fact",set+"open0",set+"saved",set+"open1",prefix+"result");
                    for (String frame : new String[]{edit,verify}) {
                        if (linear) thousand(frame,"etWeight");
                        else {
                            assertEquals("4",field(frame,"tv_repeats"));
                            thousandSteps(frame);
                        }
                    }
                    for (String name : new String[]{"in","open0","open1"}) {
                        thousand(set+name,"value");
                        assertEquals(linear ? "10" : "12",field(set+name,"repeats"));
                    }
                    for (String name : new String[]{"fact","saved"}) {
                        assertTrue(field(set+name,"tv_info").matches("1[. \\u202f]?000 (kg|кг) .*"),set+name);
                    }
                });
            }
        }
        s.check("history","Q01.extra","Show the correct last set and choices when the last set exceeds plan", () -> {
            ordered("QAnewday","XPresult","XPBday","XPB1in","XPB2in","XPB3in","XPBlast","XPskip","XPBresult");
            contains("XPBday","Dumbbell Curtsy Lunge","3x8x20 kg");
            for (int j=1;j<=3;j++) {
                String frame = "XPB"+j+"in";
                assertEquals("20",field(frame,"value"));
                assertEquals(j == 3 ? "10" : "8",field(frame,"repeats"));
            }
            contains("XPBlast","Dumbbell Curtsy Lunge","Last set, 20 kg","How many more reps",
                    "  None","  1–2 more","  3 or more");
            contains("XPskip","Finish workout?");
            contains("XPBresult","26 reps of the expected 24 reps");
        });
        s.check("history","X03.skip","After a skipped question ask again only on the third new set", () -> {
            ordered("XPBlast","XPskip","XPBresult","XPCbefore","XPCafter0","XPCafter1","XPCafter2","XPCresult");
            contains("XPBlast","How many more reps");
            contains("XPskip","Finish workout?");
            contains("XPBresult","26 reps of the expected 24 reps");
            contains("XPCbefore","count_text 3/3");
            for (String name : new String[]{"XPCbefore","XPCafter0","XPCafter1"})
                assertFalse(read(name).contains("How many more reps"),name);
            for (int j=4;j<=6;j++) {
                String frame = "XPC"+j+"in";
                assertEquals((j-1)+"/3",field(frame,"count_text"));
                assertEquals("20",field(frame,"value"));
                assertEquals("8",field(frame,"repeats"));
            }
            contains("XPCafter2","How many more reps","Last set, 20 kg");
            contains("XPCresult","24 reps of the expected 24 reps");
        });
        s.check("history","Q10.change","An edited answer changes the forecast and retains the sets", () -> {
            ordered("XPCsaved","XPCedit","XPCnew","XPCresult","XRday","XRpre");
            contains("XPCsaved","  20 kg","Your answer: at my limit");
            contains("XPCnew","  22.5 kg","Your answer: 3+ more");
            for (String name : new String[]{"XPCsaved","XPCnew"}) {
                assertEquals(3,read(name).lines().filter(line -> line.contains(" tv_info "))
                        .limit(3).filter(line -> line.endsWith("20 kg x 8 reps")).count());
            }
            contains("XRday","3x8x22.5 kg");
            contains("XRpre","  Recommended","  22.5 kg","count_text 0/3");
        });
        s.check("history","H03.changedWeight","A missed set must not be described as a clean run at that weight", () -> {
            ordered("Audit80a1in","Audit80aresult","Audit80b6in","Audit80choice","Audit80bresult",
                    "Audit80before","Audit80newbase","Audit80newbuild","Audit80newsaved","Audit80newwhy","AH80why");
            contains("Audit80newbase","tv_recom 3x8x20 kg");
            contains("Audit80newbuild","tv_recom 3x8x30 kg");
            contains("Audit80newsaved","80 workout day","tv_recom 3x8x30 kg");
            for (int i = 1; i <= 6; i++) {
                String step = "Audit80" + (i <= 3 ? "a" : "b") + i + "in";
                assertEquals(i == 1 ? "22.5" : "20", field(step,"value"));
                assertEquals(i == 1 ? "7" : "8", field(step,"repeats"));
            }
            contains("Audit80choice","3+ more","count_text 6/3");
            contains("Audit80before","7 of 8","next time 22.5 kg again");
            for (String frame : new String[]{"Audit80newwhy","AH80why"}) {
                contains(frame,"Weight next time","Dumbbell Curtsy Lunge","7 of 8","8, 8, 8, 8, 8 at 20 kg");
                assertFalse(read(frame).contains("Back to 22.5 kg — all sets went to plan with it"),
                        frame + ": the only set at 22.5 kg was 7/8");
            }
        });
        s.check("history","Q08.resume","Resume two successive transitions with one correctly named prompt each", () -> {
            ordered("BB1panel","BB1home","BB1return","BB1response","BB2panel","BB2home","BB2return","BB2response","BB3last");
            for (int j=1;j<=2;j++) {
                String id = "BB"+j;
                contains(id+"panel","Going to the next exercise","button Cancel");
                contains(id+"home","FitnessOnline in background");
                contains(id+"return",j==1 ? "Barbell curl" : "Barbell deadlift","How many more reps","Last set, 47.5 kg");
                assertFalse(read(id+"response").contains("How many more reps"));
                contains(id+"response","title "+(j+1)+"/3");
            }
            contains("BB2response","Got it: next time 50 kg");
            contains("BB3last","Finish workout?");
        });
        s.check("history","K05.reps","Two series with two extra reps on the final set increase the advice one step", () -> {
            ordered("QAbarday","BAresult","BBday","BBresult","BCday");
            for (String id : new String[]{"BA","BB"}) {
                for (int n=1;n<=3;n++) {
                    for (int j=1;j<=3;j++) {
                        String frame = id+n+j+"in";
                        assertEquals("47.5",field(frame,"value"));
                        assertEquals(j == 3 ? "10" : "8",field(frame,"repeats"));
                    }
                }
            }
            for (String name : new String[]{"QAbarday","BBday","BCday"}) {
                String weight = name.equals("BCday") ? "50" : "47.5";
                assertEquals(3,read(name).lines().filter(line -> line.contains("tv_recom 3x8x"+weight+" kg")).count());
            }
            contains("BC1why","adding 2.5 kg");
            contains("XY2why","already went up this week");
        });
        for (int position=1;position<=3;position++) {
            int n = position;
            s.check("history","X04.answer-"+n,"A clean second session allows a rating after a miss at 50 kg", () -> {
                String first = "BC"+n, second = "BT"+n;
                ordered("BBresult",first+"1in",first+"3in","BCresult",second+"4in",second+"6in",
                        second+"question",second+"why","BTresult","BR"+n);
                contains(first+"1in","  50 kg","↑ +2.5 kg");
                for (int j=1;j<=6;j++) {
                    String frame = (j<=3 ? first : second)+j+"in";
                    assertEquals(j == 1 ? "50" : "47.5",field(frame,"value"));
                    assertEquals(j == 1 ? "7" : "8",field(frame,"repeats"));
                }
                for (int j=4;j<=5;j++) assertFalse(read(second+"after"+j).contains("How many more reps"));
                if (n<3) contains(second+"after6","How many more reps");
                else contains("BT3manual","How did the last set go?");
                contains(second+"question","Last set, 47.5 kg","None","1–2 more","3 or more");
                String weight = n==1 ? "47.5" : "50";
                String answer = new String[]{"at my limit","1–2 more","3+ more"}[n-1];
                contains(second+"why","  "+weight+" kg","7 of 8","8, 8, 8, 8, 8 at 47.5 kg");
                contains("BR"+n,"Your answer: "+answer,"  "+weight+" kg","count_text 6/3");
            });
        }
        s.check("history","T07.rounds","Rest starts only at the end of each superset round in both sessions", () -> {
            ordered("K9on","SAone","SAresult","SArone","SArresult","SBoff","SBone","SBresult","SBrone","SBrresult","SBon");
            contains("K9on","switchSettingsItem AutoWeight+*");
            contains("SBoff","switchSettingsItem AutoWeight*");
            for (String id : new String[]{"SA","SAr","SB","SBr"}) {
                int first = id.endsWith("r") ? 3 : 1;
                for (int j=0;j<4;j++) {
                    int count = first+j/2;
                    String frame = id+j+count;
                    assertEquals(count+"/5",field(frame,"count_text"));
                    boolean last = j%2==1;
                    assertEquals(last,read(frame).contains("timer_start_click Stop timer"),frame);
                    if (last) assertEquals("1:00",field(frame,"timer_text"));
                    String after = id+"after"+j;
                    contains(after,last ? "title 1/2 Legs" : "title 2/2 Deltoids");
                    if (!last) assertFalse(read(after).contains("timer_start_click Stop timer"),after);
                }
                // During paging the exported tree may contain fractions of both cards.
                // Verify the countdown on the settled card before the next round.
                contains(id+"timer","timer_start_click Stop timer","title 1/2 Legs");
                assertTrue(field(id+"timer","timer_text").matches("0:5[0-9]"),id);
                contains(id+"result","goalText","reps of the expected");
            }
        });
        s.check("history","T04.control","Without advice the planned minute applies even after 10 of 12", () -> {
            ordered("K9off","K9list","K9plain1","K9plain2","K9plain3","K9plain4","K9timer","K9result","K9on");
            contains("K9off","switchSettingsItem AutoWeight*");
            contains("K9list","tv_recom 4x12x20 kg");
            for (int j=1;j<=4;j++) {
                String name = "K9plain"+j;
                assertEquals(j==3 ? "10" : "12",field(name+"in","repeats"));
                assertFalse(read(name).contains("composeWeightRecommendation"));
                assertEquals("1:00",field(name,"timer_text"));
            }
            assertTrue(field("K9timer","timer_text").matches("0:5[5-9]"));
            contains("K9on","switchSettingsItem AutoWeight+*");
        });
        s.check("history","L01.englishReason","Reason uses correct English agreement after late misses", () -> {
            contains("KC2why","10, 10, 9, 9");
            assertFalse(read("KC2why").contains("two reps doesn't count"),"Incorrect verb or capitalization");
        });
        s.check("history","K04.twoDays","Clean runs and late misses allow growth, an early miss does not", () -> {
            ordered("QAseriesday","KAresult","KBday","KBresult","KCday");
            int[][] first = {{10,10,10,10},{10,10,9,9},{9,10,10,10}};
            String[] next = {"22.5","22","20"};
            for (int i=0;i<first.length;i++) {
                String index = String.valueOf(i+1);
                contains("KA"+index+"why","no history");
                for (String prefix : new String[]{"KA","KB"}) {
                    for (int j=0;j<4;j++) {
                        String frame = prefix+index+(j+1)+"in";
                        assertEquals(j+"/4",field(frame,"count_text"));
                        assertEquals("20",field(frame,"value"));
                        assertEquals(String.valueOf(prefix.equals("KA") ? first[i][j] : 10),field(frame,"repeats"));
                    }
                }
                contains("KCday","tv_recom 4x10x"+next[i]+" kg");
                contains("KC"+index+"why","  "+next[i]+" kg","How we worked it out");
            }
            contains("KB2why","10, 10, 9, 9 of 10");
            contains("KB3why","9, 10, 10, 10 of 10");
            contains("KC1why","Two workouts in a row");
            contains("KC2why","before that 10, 10, 9, 9");
            contains("KC3why","One workout to plan");
        });
        s.check("history","K08.raised","Eight of ten on the first higher load brings the previous load back", () -> {
            ordered("KC1why","K8rise","K81in","K81","K8why");
            contains("KC1why","22.5 kg","outgrown 20 kg");
            assertEquals("22.5",field("K81in","value"));
            assertEquals("8",field("K81in","repeats"));
            contains("K81","tv_info 22.5 kg x 8 reps","  20 kg");
            assertEquals("20",field("K81","value"));
            contains("K8why","Set 1: 8 of 10");
        });
        s.check("history","K07.noGrowth","A short set reduces the load, excess reps cannot increase it mid-session", () -> {
            ordered("SKplan","SKshort1","SKexceed2","SKlower3","SK2plan","SKhigh1");
            assertEquals("20",field("SKplan","value"));
            assertEquals("12",field("SK2plan","value"));
            for (String[] row : new String[][]{
                    {"SKshort1","20","9","18"}, {"SKexceed2","18","13","18"},
                    {"SKlower3","18","4","18"}, {"SKhigh1","16","8","12"}}) {
                String name = row[0];
                assertEquals(row[1],field(name+"in","value"));
                assertEquals(row[2],field(name+"in","repeats"));
                assertEquals(row[1]+" kg x "+row[2]+" reps",field(name,"tv_info"));
                assertEquals(row[3],field(name,"value"));
                contains(name,"  "+row[3]+" kg");
            }
            contains("SKexceedwhy","13 of 10","don't raise the weight mid-workout");
            contains("SKhighwhy","8 of 10 at 16 kg instead of 12 kg");
        });
        s.check("history","F03.watchUpdate","An incoming set preserves a 33 kg phone draft", () -> {
            ordered("S34begun","S34manual","S34incoming");
            contains("S34begun","count_text 0/4","  14 kg");
            assertEquals("33",field("S34manual","value"));
            contains("S34incoming","count_text 1/4","  14 kg","tv_info 14 kg x 10 reps");
            assertEquals("33",field("S34incoming","value"));
        });
        for (String key : new String[]{"IIlin","IIpyr"}) {
            s.check("history","F09."+key,"Details from both targets and return to the same set after three dismissals", () -> {
                ordered(key+"view",key+"row",key+"bottom",key+"rowclosed",key+"icon",key+"iconclosed",
                        key+"back",key+"backclosed");
                String counter = field(key+"view","count_text");
                for (String route : new String[]{"row","icon","back"}) {
                    String sheet = key+route;
                    contains(sheet,"30-degree incline dumbbell bench press","How we worked it out","GOT IT");
                    if (key.equals("IIpyr")) contains(sheet,"Why these weights","Steps: 14 · 16 · 18 · 20 kg");
                    else contains(sheet,"Why this weight","Few sets at 1000 kg");
                    assertEquals(counter,field(sheet+"closed","count_text"));
                }
            });
        }
        s.check("history","R03.free","Non-subscriber follows the plan through all six positions", () -> {
            ordered("CmixFull","CMixPress3","Ctime2","Ctime3","CMixPy1in","CMixPy2in",
                    "CMixPy3in","CMixPy4in","CMixSS01","CMixSS11","CMixSS22","CMixSS32","CMixresult");
            contains("CmixFull","tv_title Cycling","tv_title Plank","tv_recom 12x10 kg - 10x12 kg - 8x14 kg - 6x16 kg");
            contains("CMixPos1","  AutoWeight","  15 kg");
            assertEquals("3/3",field("CMixPress3","count_text"));
            assertEquals("5/5",field("Ctime2","count_text"));
            assertEquals("1/1",field("Ctime3","count_text"));
            for (int step=0;step<4;step++) {
                String frame = "CMixPy"+(step+1)+"in";
                String kg = String.valueOf(10+2*step);
                contains(frame,"  AutoWeight","  "+kg+" kg");
                assertEquals(kg,field(frame,"value"));
                assertEquals(String.valueOf(12-2*step),field(frame,"repeats"));
                assertEquals(step+"/4",field(frame,"count_text"));
            }
            for (String frame : new String[]{"CMixSS01in","CMixSS11in","CMixSS22in","CMixSS32in"}) {
                assertEquals("15",field(frame,"value"));
                assertEquals("8",field(frame,"repeats"));
            }
            contains("CMixresult","text_view_date_title QACmixed","92 reps of the expected 92 reps",
                    "2,576 kg of the expected 2,576 kg","5 min of the expected 5 min","15 sec of the expected 15 sec");
        });
        s.check("history","R03.disabled","Mixed day with a replaced exercise, no adaptation, cancel then finish", () -> {
            ordered("Toff","offMixDay","offMixReplaced","offMixFirst3","offBikepost","offPlankpost",
                    "offPy4","offSS01","offSS11","offSS22","offSS32","offMixedConfirm","offMixedCancel","offMixedresult");
            contains("Toff","switchSettingsItem AutoWeight*");
            contains("offMixDay","tv_title 45-degree incline dumbbell bench press");
            contains("offMixReplaced","title Machine incline chest press");
            contains("offMixFirst3","count_text 3/3","tv_info 15 kg x 8 reps");
            contains("offBikepost","count_text 5/5","tv_info 5 min");
            contains("offPlankpost","count_text 1/1","tv_info 15 sec");
            contains("offPy4","count_text 4/4");
            for (String reps : new String[]{"12","10","8","6"}) {
                contains("offPy4","tv_info 1,000 kg x "+reps+" reps");
            }
            for (String frame : new String[]{"offMixFirst1in","offPy1in","offSS01in","offSS11in"}) {
                assertFalse(read(frame).contains("composeWeightRecommendation"), frame);
            }
            contains("offMixedConfirm","Finish workout?","button2 NO");
            contains("offMixedCancel","count_text 2/2");
            contains("offMixedresult","text_view_date_title QAmix","92 reps of the expected 92 reps");
        });
        s.check("history","B14.alternative","Two fresh targeted courses, matched replacement and completed first days", () -> {
            ordered("TargetA","TargetP1","Targetbar","Tg2in1","Tg2in2","Tgresult","Tgupdated",
                    "Toff","Offcourse","OffP1","Offbar","Off2in1","Off2in2","Offresult","Offupdated");
            for (String root : new String[]{"Tg","Off"}) {
                boolean enabled = root.equals("Tg");
                String prefix = enabled ? "Target" : "Off";
                contains(enabled ? "TargetA" : "Offcourse","  0/24","  Building muscle: focus on arms");
                contains(prefix+"P1","tv_title Flat chest press","tv_recom 2x15x10 kg");
                contains(prefix+"list","tv_title Horizontal barbell bench press","tv_recom 2x15x15 kg");
                assertEquals(enabled,read(prefix+"bar").contains("composeWeightRecommendation"));
                for (int set=1;set<=2;set++) {
                    String name = root+"2in"+set;
                    assertEquals("15",field(name,"value"));
                    assertEquals("15",field(name,"repeats"));
                }
                contains(root+"result","270 reps of the expected 270 reps","2,580 kg of the expected 2,580 kg");
                contains(root+"result3","Horizontal barbell bench press","Repeats: 30 Kilograms: 450");
                contains(root+"updated","  1/24","tv_title legs");
            }
        });
        for (boolean enabled : new boolean[]{false,true}) {
            s.check("history","A08." + (enabled ? "enabled" : "disabled"),
                    "Subscriber preference survives restart and subsequent sign-in", () -> {
                String[] frames = enabled ? new String[]{"Aon","onReopen","ArelOn"}
                        : new String[]{"Aoff","offReopen","Arel"};
                ordered(frames);
                for (String frame : frames) {
                    var flags = read(frame).lines().filter(line -> line.contains("switchSettingsItem AutoWeight")).toList();
                    assertEquals(1, flags.size());
                    assertTrue(flags.get(0).endsWith(enabled ? "AutoWeight+*" : "AutoWeight*"), frame);
                }
            });
        }
        s.check("history","B16.course","Restore the original course after switching test users", () -> {
            ordered("Arestore","Crestore","Areturn");
            for (String name : new String[]{"Arestore","Areturn"}) {
                contains(name,"  2/33","General muscle building","tv_title legs+lateral deltoids");
                assertFalse(read(name).contains("  1/24"));
            }
            contains("Crestore","  1/24","tv_title back+biceps");
            assertFalse(read("Crestore").contains("  2/33"));
        });
        s.check("history","A05.subscriberOnly","Tapping the subscription-only control leaves it unchanged", () -> {
            ordered("Cflag","CflagTap","CflagAfter");
            String initial = null;
            for (String name : new String[]{"Cflag","CflagTap","CflagAfter"}) {
                var lines = read(name).lines().filter(line -> line.contains("switchSettingsItem")
                        || line.contains("tvSettingsItemDescription")).toList();
                int index = java.util.stream.IntStream.range(0,lines.size())
                        .filter(i -> lines.get(i).contains("switchSettingsItem AutoWeight")).findFirst().orElse(-1);
                assertTrue(index >= 0 && index+1 < lines.size(), name);
                String state = lines.get(index).replaceFirst("^.*AutoWeight","AutoWeight");
                if (initial == null) initial = state;
                assertEquals(initial, state, name);
                assertTrue(lines.get(index+1).endsWith("Available by subscription"), name);
            }
        });
        s.check("history","A05.straight","Unsubscribed workout preserves three 15 kg sets and both totals", () -> {
            ordered("CfreeDay","CgripDone","Cpress","CpaidOff1in","CpaidOff2in","CpaidOff3in",
                    "CpaidOffend","Cresult","Cfacts","CfreeAfter");
            contains("CfreeDay","tv_recom 10 reps","tv_recom 3x8x15 kg");
            for (int i=1;i<=3;i++) {
                String name = "CpaidOff"+i+"in";
                assertEquals((i-1)+"/3",field(name,"count_text"));
                contains(name,"  15 kg","  AutoWeight");
                assertEquals("15",field(name,"value"));
                assertEquals("8",field(name,"repeats"));
            }
            contains("CpaidOffend","Finish workout?");
            contains("Cresult","34 reps of the expected 34 reps","720 kg of the expected 720 kg");
            assertEquals(3,read("Cfacts").lines().filter(line -> line.endsWith("tv_info 15 kg x 8 reps")).count());
            contains("CfreeAfter","tv_recom 3x8x15 kg","circle_progress_bar_value 100%");
        });
        for (String frame : new String[]{"Cleft","Ccenter","Cright","Clocksymbol","Clightsheet"}) {
            s.check("history","F11."+frame,"Subscription sheet with 60 to 70 kg example and dismissal", () ->
                    contains(frame,"Turn on AutoWeight","  60 kg","  70 kg","↑ +10 kg","TURN ON AUTOWEIGHT","Not now"));
        }
        s.check("history","L08.entry","Both routes reach the same subscription benefit", () -> {
            ordered("Clocksymbol","Csubscription","CbenefitTap","Cother","Cotherbenefit");
            for (String frame : new String[]{"Csubscription","Cother"})
                contains(frame,"subscription_title ANNUAL SUBSCRIPTION","subscription_title MONTHLY SUBSCRIPTION");
            for (String frame : new String[]{"CbenefitTap","Cotherbenefit"})
                contains(frame,"subscription_title Auto-switch for exercises","subscription_description During a linear workout");
        });

        for (String code : new String[]{"ru","de","fr"}) {
            s.check("history","F05.reopen-" + code,"Reopen 1000 in both plan types and set editors", () -> {
                thousand(code+"PlanL","etWeight");
                thousandSteps(code+"PlanP");
                for (String kind : new String[]{"P","L"}) {
                    String name = code+kind+"1000";
                    assertTrue(field(name,"tv_info").matches("1[ .,\u202f]?000.*"));
                    thousand(name+"edit","value");
                }
            });
            s.check("history","F08.locale-" + code,"Edited minutes and seconds survive a language change", () -> {
                for (String[] row : new String[][]{{"min","6","6/5"},{"sec","12","1/1"}}) {
                    String name = code+row[0];
                    assertEquals(row[2],field(name,"count_text"));
                    assertTrue(field(name,"tv_info").matches(row[1]+"[^0-9]+"));
                }
            });
        }
        s.check("history","R03.summary","Strength, cardio, timed, pyramid and superset in one result", () -> {
            ordered("mixedDay","mixA3","Cyclepost","plankFact","pFact","sec12Open",
                    "min6Open","MIXSS01","MIXSS11","MIXSS22","MIXSS32","MIXSSask3",
                    "mixAskFinish","mixNO","mixedresult");
            contains("mixedDay","Cycling","Plank","12x1,000 kg","2x8x15 kg");
            contains("MIXSSask3","Last set, 14 kg","45-degree incline dumbbell fly");
            contains("mixAskFinish","Finish workout?");
            contains("mixedresult","67 reps of the expected 92 reps","6 min of the expected 5 min",
                    "12 sec of the expected 15 sec");
        });
        s.check("history","F05.pyramid","All four plan inputs and saved set retain 1000", () -> {
            ordered("mixedPplan","mixedReopen","thousand1in","pFact","pEdit","editP1000after");
            for (String f : new String[]{"mixedPplan","mixedReopen"})
                thousandSteps(f);
            for (String f : new String[]{"thousand1in","pEdit"}) thousand(f,"value");
            for (String f : new String[]{"pFact","editP1000after"})
                assertEquals("1000 kg x 12 reps",field(f,"tv_info").replaceFirst("^1[,\\p{Zs}]?000", "1000"));
        });
        s.check("history","F08.seconds","Stopped timer populates 7 seconds, manual edit keeps 12", () -> {
            ordered("plankFill","plankTimer","plankRun","plankStop","plankFact","plankOpen","plankEdit","sec12Open");
            contains("plankFill","15 Seconds","value 15*");
            contains("plankTimer","Stop timer");
            contains("plankStop","value 7*");
            contains("plankOpen","tv_info 7 sec");
            assertEquals("7",field("plankEdit","value"));
            assertEquals("12 sec",field("sec12Open","tv_info"));
        });
        s.check("history","F08.minutes","Cardio 5 minutes, edit to 6", () -> {
            ordered("Cyclepre","Cyclein","Cyclepost","min5","minEdit","min6Open");
            contains("Cyclepre","Recommended time: 5 min","value Enter minutes");
            contains("Cyclein","value 5*");
            contains("Cyclepost","count_text 5/5");
            assertEquals("5 min",field("min5","tv_info"));
            assertEquals("5",field("minEdit","value"));
            assertEquals("6 min",field("min6Open","tv_info"));
        });
        s.check("history","K02.cardio","No weight advice on timed controls", () -> {
            for (String f : new String[]{"Cyclepre","PlankForm","plankOpen","min5"}) {
                assertFalse(read(f).contains("  Recommended\n"),f);
                assertFalse(read(f).contains("  Next time\n"),f);
                assertFalse(read(f).contains(" kg"),f);
            }
            contains("mixApre","  Recommended","16 kg");
        });
        s.check("history","H05.replacement","Replaced and original exercises keep their own weights", () -> {
            ordered("PreSwapValue","origRet","swapStarted","swapIn","swapSaved","swapBack","swapresult");
            contains("PreSwapValue","Low cable crossover","value 2.5*","for each side");
            for (String f : new String[]{"origRet","swapStarted"}) contains(f,"value 8*","count_text 0/4");
            contains("swapIn","Low cable crossover","value 2.5*","count_text 0/4");
            contains("swapSaved","2.5 kg x 12 reps","count_text 1/4");
            contains("swapBack","value 8*","count_text 1/4","12 kg x 6 reps");
            assertFalse(read("swapBack").contains("2.5 kg x 12 reps"));
            contains("swapresult","12 reps of the expected 36 reps");
        });
        s.check("history","K14.thirdThree","Three missed reps reduce the final step and next workout", () -> {
            ordered("P28sheet","P28s2end","P28why2","P28s34in","P28out","P28result");
            contains("P28sheet","Steps: 9 · 10 · 12 · 14 kg");
            contains("P28s2end","12 kg x 5 reps","10 kg x 10 reps","9 kg x 12 reps");
            contains("P28why2","5 of 8","Steps: 9 · 10 · 12 · 12 kg");
            contains("P28s34in","value 12*","repeats 6*");
            contains("P28out","step 3: 5 of 8","Steps: 8 · 9 · 10 · 12 kg");
            contains("P28result","33 reps of the expected 36 reps");
        });
        s.check("history","K15.previous","Blank initial weight uses prior forecast for this exercise", () -> {
            ordered("P28out","QAblankday","QAblankcard","QAblanksheet");
            contains("QAblankday","12 - 10x14 kg - 8x16 kg - 6x18 kg");
            contains("QAblankcard","value 8*","count_text 0/4");
            for (String frame : new String[]{"P28out","QAblanksheet"})
                contains(frame,"30-degree incline dumbbell fly","Steps: 8 · 9 · 10 · 12 kg");
        });
        s.check("history","H11.manual","The actual set can differ from its advice", () -> {
            ordered("Manual10","ManualFact");
            contains("Manual10","  60 kg","value 33*","repeats 10*");
            assertEquals("33 kg x 10 reps",field("ManualFact","tv_info"));
        });
        s.check("history","H12.edit","One edited value survives with the same counter", () -> {
            ordered("S4confirm","H12before","H12after","rm4p");
            contains("S4confirm","count_text 4/3");
            contains("H12before","title Set editing","value 17*","repeats 9*");
            contains("H12after","count_text 4/3");
            assertEquals("17 kg x 9 reps",field("H12after","tv_info"));
            assertEquals(1, read("H12after").lines().filter(x -> x.contains("17 kg x 9 reps")).count());
            contains("rm4p","count_text 3/3");
        });
        s.check("history","K02.band","No weight or advice on banded row", () -> {
            ordered("band0","band2","band3");
            for (String f : new String[]{"band0","band2"}) {
                contains(f,"banded row");
                for (String marker : new String[]{"  Recommended","  Next time"," value "})
                    assertFalse(read(f).contains(marker), marker);
            }
            contains("band2","count_text 2/3");
            contains("band3","Finish workout?");
        });
        s.check("history","K04.growth","Growth follows two completed days", () ->
                contains("W3why","  16 kg","↑ +1 kg","15 kg mastered","Two workouts in a row"));
        s.check("history","K07.hold","No immediate increase after overshoot or a reduction", () -> {
            contains("Wchosen","26 kg x 12 reps","value 25*");
            contains("Q12A1","25 kg x 7 reps","value 22.5*","count_text 1/3");
            contains("Q12A2","value 22.5*","count_text 2/3");
        });
        s.check("history","K12.bar","Bar weight converts in both units", () -> {
            contains("FracKg","including the 8 kg bar","21.25 kg");
            contains("FracLb","including the 17.6 lbs bar","46.8 lbs");
        });
        s.check("history","K16.partner","Distinct partner counters and recommendations", () -> {
            contains("SSday","3x8x22 kg","3x8x15 kg");
            contains("SS01","title 2/4","count_text 1/3","value 20*","22 kg x 7 reps");
            contains("SS11","title 3/4","count_text 1/3","value 15*","15 kg x 8 reps");
            contains("SS22","title 2/4","count_text 2/3");
            contains("SS32","title 3/4","count_text 2/3");
        });
        s.check("history","Q10.three","Three answers with corresponding forecasts", () -> {
            contains("MCBcheck","Your answer: at my limit","  25 kg");
            contains("MCCcheck","Your answer: 1–2 more","  25 kg");
            contains("MDCcheck","Your answer: 3+ more","  27.5 kg");
        });
        s.check("history","Q11.delay","Prompt present after 16 seconds and reopened", () -> {
            assertTrue(ordered("SS53","SSquestion").toSeconds() >= 16);
            ordered("SSquestion","SSDpre","S3ask");
            for (String f : new String[]{"SSquestion","S3ask"}) contains(f,"How many more","Last set, 15 kg");
        });
        s.check("history","F10.up","Teal increase inside sheet", () -> chip("W3why","↑"));
        s.check("history","F10.down","Pink reduction inside sheet", () -> chip("H1mid","↓"));
        s.check("history","F10.steady","Neutral hold inside sheet", () -> chip("H2mid","="));
        s.check("history", "K06.first9", "20 to 18 kg", () -> adjustment("H11", new int[]{9}, 20, 18));
        s.check("history", "K06.second9", "Hold 14 kg", () -> adjustment("H22", new int[]{10,9}, 14, 14));
        s.check("history", "K06.second8", "20 to 18 kg", () -> adjustment("H32", new int[]{10,8}, 20, 18));
        s.check("history", "K06.third8", "Hold 12 kg", () -> adjustment("H43", new int[]{10,10,8}, 12, 12));
        s.check("history", "K06.third7", "20 to 18 kg", () -> adjustment("J13", new int[]{10,10,7}, 20, 18));
        s.check("history", "T04.intermediate", "150, 150, 180, then 150 seconds", () -> {
            adjustment("J23", new int[]{12,12,10}, 20, 20);
            for (String frame : new String[]{"J21","J22","J2last4"}) assertEquals("2:30", field(frame,"timer_text"));
            assertEquals("3:00", field("J23","timer_text"));
        });
        s.check("history", "H01.new", "3x10 at 25 kg, first-time reason", () -> {
            contains("Nday", "3x10x25 kg");
            contains("Nwhy", "25 kg", "First time", "no history");
            assertEquals("25", field("Nnewpre", "value"));
            assertFalse(read("Nnewpre").contains(" tv_info "));
        });
        s.check("history", "F02.forecast", "Next time only after completion or exit", () -> {
            for (String frame : new String[]{"Nbefore","Nnew1","XpA2"}) contains(frame, "  Recommended", "25 kg");
            for (String frame : new String[]{"Nout","XpAf3"}) {
                contains(frame, "  Next time", "25 kg");
                assertEquals("Kilograms", field(frame, "value"));
            }
        });
        s.check("history", "F03.blur", "Clear and blur does not refill", () ->
                assertEquals("Kilograms", field("XpAcleared", "value")));
        s.check("history", "F03.ring", "Repetition ring applies 60 kg and 10 reps without saving", () -> {
            assertEquals("33", field("Manual33", "value"));
            assertEquals("10", field("ManualTap", "repeats"));
            contains("Manual33","  60 kg","repeats_text 10","count_text 1/3");
            assertEquals("60", field("ManualTap", "value"));
            assertEquals("1/3", field("ManualTap", "count_text"));
        });
        s.check("history", "F03.keyboard", "Manual set saved as entered", () -> {
            assertEquals("33", field("Manual10", "value"));
            assertEquals("33 kg x 10 reps", field("ManualFact","tv_info"));
        });
        for (String[] row : new String[][]{{"N33","Nblb2","B33"},{"Re33","Re72","ReBack"}}) {
            s.check("history", "F04." + row[0], "Retain the manual equivalent of 33 kg instead of adopting the 60 kg suggestion", () -> {
                contains(row[0], "60 kg", "title 2/4");
                assertEquals("33", field(row[0],"value"));
                WeightDisplay.assertRoundTrip("33", field(row[1],"value"), field(row[2],"value"));
            });
        }
        s.check("history","F04.stability","Three unit switches and a page change do not accumulate drift", () -> {
            ordered("AF81entered","AF81pounds0","AF81return0","AF81pounds1","AF81return1",
                    "AF81pounds2","AF81return2","AF81again");
            contains("AF81entered","40 kg","title 2/4");
            assertEquals("33", field("AF81entered","value"));
            String first = field("AF81return0","value");
            for (int i = 0; i < 3; i++) {
                String kg = field("AF81return" + i,"value");
                WeightDisplay.assertRoundTrip("33", field("AF81pounds" + i,"value"), kg);
                assertEquals(first, kg);
            }
            assertEquals(first, field("AF81again","value"));
        });
        s.check("history", "F06.conversion", "21.25 kg, 20 kg and 225 lb", () -> {
            for (String[] pair : new String[][]{{"FracKg","21.25 kg"},{"FracLb","46.8 lbs"},
                    {"Twenty","20 kg"},{"twentyLb","44.1 lbs"},{"lb225","225 lbs"},{"kg225","102.06 kg"}})
                assertEquals(pair[1] + " x 10 reps", field(pair[0],"tv_info"));
        });
        s.check("history", "F07.comment", "Comment only preserves 21.25 kg", () -> {
            contains("commentbefore", "comment QA95");
            assertEquals("21.25 kg x 10 reps", field("commentKg","tv_info"));
            assertEquals("20 kg x 10 reps", field("Twenty","tv_info"));
        });
        s.check("history", "T02.final", "90 seconds despite a 60-second plan", () -> {
            contains("Hedit0","numberpicker_input 01","numberpicker_input 00");
            contains("H1init","Rest between sets","1.5 min","+30 sec");
            contains("H1last4","count_text 4/4","timer_text 1:30","+30 sec");
        });
        s.check("history", "T07.rounds", "Only the second partner starts rest", () -> {
            for (int i = 0; i < 6; i++) {
                String frame = "SS" + i + "end";
                assertEquals((i / 2 + 1) + "/3", field(frame,"count_text"));
                assertEquals(i % 2 == 1, read(frame).contains("timer_start_click"), frame);
            }
        });
        for (String q : new String[]{"W21question", "W23question", "SSquestion"}) {
            s.check("history", "Q01." + q, "Last set and three answer options", () -> {
                boolean first = q.startsWith("W21");
                contains(q, first ? "30-degree" : "45-degree", "bench press",
                        first ? "Last set, 22 kg" : "Last set, 15 kg", "  None","  1–2 more","  3 or more");
            });
        }
        s.check("history", "Q03.extra", "Adding a fourth set preserves the previous answer", () -> {
            contains("S4added","count_text 4/3","Your answer: 1–2 more");
            assertFalse(read("S4added").contains("How many more"));
        });
        s.check("history", "X06.change", "Extra answer changed and final test set removed", () -> {
            contains("S4confirm","count_text 4/3","Your answer: 3+ more");
            contains("H12after","17 kg x 9 reps");
            contains("rm4p","count_text 3/3");
            assertFalse(read("rm4p").contains("17 kg x 9 reps"));
        });
        s.check("history", "H07.reports", "Two separate results and totals", () -> {
            contains("Nresult","5 workout day","110 reps of the expected 150 reps");
            contains("Xresult","5 workout day","40 reps of the expected 150 reps");
            assertNotEquals(field("Nresult","time"), field("Xresult","time"));
        });
        s.check("history", "W13.phone", "Four sequential removals", () -> {
            for (int i = 4; i > 0; i--) assertEquals((i - 1) + "/3", field("matched" + i + "p","count_text"));
        });
        s.check("history","H02.sameTarget","Restored rep goal uses matching history over a more recent different goal", () -> {
            ordered("T57h2final","HT3day","HT4why1","RSnew","RSnext","RSwhy2");
            contains("T57h2final", "20 kg x 4 reps");
            contains("HT3day", "3x7x47.5 kg");
            contains("HT4why1", "Barbell deadlift", "5, 5, 5 of 7");
            contains("RSnew", "3x8x20 kg");
            assertEquals("47.5 kg x 5 reps", field("RSnext", "tv_info"));
            assertEquals("20", field("RSnext", "value"));
            contains("RSwhy2", "Barbell deadlift", "at 20 kg: 4, 4, 4 of 8");
        });
        s.check("history","T06.longPlan","Four-minute planned rest survives changes in performance", () -> {
            ordered("HT0plan2", "HT031", "HT131", "HT231", "HT331");
            contains("HT0plan2","numberpicker_input 04", "numberpicker_input 00");
            for (String id : new String[]{"HT031","HT131","HT231","HT331"}) {
                contains(id, "timer_start_click Stop timer", "count_text 1/3");
                assertTrue(Math.abs(240 - restSeconds(id)) <= 1, id);
            }
        });
        s.check("history","K13.progression","Plan on first visit, increased steps after two completions", () -> {
            ordered("QPawhy", "QParesult", "QPbwhy", "QPbresult", "QPcday", "QPcwhy", "QPcresult");
            contains("QPawhy", "No history for this exercise", "Steps: 12 · 14 · 16 · 18 kg");
            contains("QPbwhy", "All steps on plan", "Steps: 12 · 14 · 16 · 18 kg");
            contains("QPcday", "12x12 kg - 10x14 kg - 8x16 kg - 6x18 kg");
            contains("QPcwhy", "Steps: 12.5 · 15 · 17.5 · 20 kg");
            for (String id : new String[]{"QPa", "QPb", "QPc"}) {
                String[] expected = id.equals("QPc") ? new String[]{"12.5","15","17.5","20"}
                        : new String[]{"12","14","16","18"};
                for (int i = 0; i < expected.length; i++) {
                    assertEquals(i + "/4", field(id + "step" + i, "count_text"));
                    assertEquals(expected[i], field(id + "step" + i, "value"));
                }
                assertEquals("YES", field(id + "final", "button1"));
                assertFalse(read(id + "final").contains("How many more"));
                contains(id + "result", "72 reps of the expected 72 reps", "1,040 kg of the expected 1,040 kg");
            }
        });
        s.check("history","K13.explanation","Distinct planned weights are not described as repeated", () -> {
            contains("QPcday", "12x12 kg - 10x14 kg - 8x16 kg - 6x18 kg");
            contains("QPcwhy", "Two workouts in a row");
            assertFalse(read("QPcwhy").contains("plan had steps with the same weight"),
                    "All four planned weights differ");
        });
        s.check("history","K15.blank","Unchanged blank first step gains a suggestion only after history", () -> {
            ordered("QAkettday","R75zero","R76rwhy","R76rresult","R75firstday","R75firstcard","R75firstwhy");
            for (String id : new String[]{"QAkettday","R75firstday"})
                contains(id, "75 workout day", "Kettlebell double high pull", "12 - 10x14 kg - 8x16 kg - 6x18 kg");
            assertEquals("Kilograms", field("R75zero","value"));
            assertFalse(read("R75zero").contains("composeWeightRecommendation"));
            contains("R76rwhy", "Kettlebell double high pull", "No history for this exercise");
            contains("R76rresult", "36 reps of the expected 36 reps", "1,040 kg of the expected 1,040 kg");
            assertEquals("12", field("R75firstcard","value"));
            contains("R75firstwhy", "All steps on plan", "Steps: 12 · 14 · 16 · 18 kg");
        });
        s.check("history","K15.linear","First weight inferred from prior linear history", () -> {
            contains("QAzeroday", "12 - 10x14 kg - 8x16 kg - 6x18 kg");
            contains("QAzerocard", "16 kg x 10 reps", "14 kg x 10 reps");
            assertEquals("10", field("QAzerocard", "value"));
            contains("QAzeroWhy", "Weights from your past workouts", "Steps: 10 · 12 · 14 · 16 kg");
        });
        s.check("history","R01.entry","Input retains weight, countdown and set on a long history", () -> {
            ordered("RSkey0", "RSkey1", "RSkey2", "RSkey3", "RStwo");
            for (String id : new String[]{"RSkey0","RSkey1","RSkey2","RSkey3"}) {
                assertEquals("45", field(id,"value"));
                assertEquals("1/3", field(id,"count_text"));
                // The keyboard covers the history row while editing.
                if (!id.equals("RSkey1")) assertEquals("#21", field(id,"tv_number"));
            }
            assertTrue(restSeconds("RSkey0") > restSeconds("RSkey3"));
            contains("RStwo", "count_text 2/3", "tv_number #22", "45 kg x 8 reps");
        });
        s.check("history","T03.expired","No countdown restarts after the question outlasts rest", () -> {
            ordered("R732before","R732after","R732close","R732return","R732next");
            assertEquals(90, restSeconds("R732before"));
            contains("R732after","How many more");
            contains("R732close","How many more");
            assertTrue(ordered("R732after","R732close").toSeconds() > 90);
            for (String id : new String[]{"R732return", "R732next"}) {
                contains(id, "title 3/3", "progress_timer Edit rest time");
                assertFalse(read(id).contains("timer_start_click Stop timer"));
                assertEquals(60, restSeconds(id)); // Editable plan of the next exercise.
            }
        });
        s.check("history","T03.short","90 second rest counts time spent answering", () -> {
            var elapsed = ordered("R731before","R731after","R731close","R731return");
            assertEquals("1:30", field("R731before","timer_text"));
            contains("R731after","How many more");
            contains("R731close","How many more");
            assertTrue(elapsed.toSeconds() >= 12 && elapsed.toSeconds() <= 16);
            int remaining = restSeconds("R731return");
            assertEquals(90, remaining + elapsed.toMillis() / 1000.0, 2.0);
            assertTrue(restSeconds("R731next") < remaining);
        });
        s.check("history","K13.rising","12/10/8/6 plan, four ascending loading steps", () -> {
            contains("P7day","12x12 kg - 10x14 kg - 8x16 kg - 6x18 kg");
            contains("P7sheet","Steps: 16 · 18 · 20 · 22 kg");
            pyramid("P7", new int[]{11,10,8,6}, new int[]{16,16,18,20});
        });
        s.check("history","K13.falling","6/8/10/12 plan with decreasing load", () -> {
            contains("P8day","6x18 kg - 8x16 kg - 10x14 kg - 12x12 kg");
            contains("P8sheet","Steps: 22 · 20 · 18 · 16 kg");
            pyramid("P8", new int[]{6,7,10,12}, new int[]{22,20,18,16});
        });
        s.check("history","K13.mixed","Non-monotone reps are recognized", () -> {
            contains("P9day", "12x12 kg - 10x14 kg - 8x16 kg - 10x14 kg");
            contains("P9sheet", "each step gets its own weight");
            contains("P9final", "Finish workout?");
        });
        s.check("history","K14.first","One missed rep on step one reduces remaining weights", () -> {
            contains("P7s01","16 kg x 11 reps");
            contains("P7why0","Steps: 16 · 16 · 18 · 20 kg");
            contains("P7out","Steps: 16 · 18 · 20 · 22 kg");
        });
        s.check("history","K14.second","One missed rep on step two keeps weights", () -> {
            contains("P8s12","20 kg x 7 reps");
            contains("P8why1","Steps: 22 · 20 · 18 · 16 kg");
        });
        s.check("history","W04.duration","Three wear confirmations last about 1.5 s each", () -> {
            String[] windows = read("SavedTiming").strip().split("\\R");
            assertEquals(3,windows.length);
            for (int n=0; n<windows.length; n++) {
                String[] row=windows[n].split(" ");
                assertTrue(row[0].endsWith(n<2 ? "q12wear.mp4" : "mdwear.mp4"));
                double start=Double.parseDouble(row[1]), end=Double.parseDouble(row[2]);
                assertEquals(1.5,end-start,0.2,"Visible phase " + (n+1));
                if (n==1) assertTrue(start>Double.parseDouble(windows[0].split(" ")[2]));
            }
        });
        s.check("history","T01.extra","Extended timer starts after a short set and continues at exit", () -> {
            contains("SSA1","24 kg x 7 reps","timer_text 1:30","+30 sec");
            ordered("SSA1","SSA3","SSAend");
            contains("SSA3","title 1/4","count_text 3/3","timer_text 1:30");
            contains("SSAend","title 2/4","count_text 0/3","timer_start_click");
            assertTrue(field("SSAend","timer_text").matches("1:[12][0-9]|1:30"));
        });
        s.check("history","T05.badge","Extra 30 s shown in the sheet and on the timer", () -> {
            contains("H1init","Rest between sets","1.5 min","+30 sec");
            contains("H11","timer_text 1:30","+30 sec");
        });
        s.check("history","Q05.pair","Superset prompts are associated with B and C only", () -> {
            ordered("MC4P","MCBcheck","MC5P","MCCcheck","MCfinal","MCno");
            contains("MC4P","title 2/4","count_text 3/3");
            contains("MC5P","title 3/4","count_text 3/3");
            contains("MCBcheck","title 2/4","Your answer: at my limit");
            contains("MCCcheck","title 3/4","Your answer: 1–2 more");
            contains("MCno","title 4/4","How did the last set go?");
        });
        s.check("history","W04.none","Phone shows the answer for B and recalculates", () -> {
            assertAdviceLabel(read("MC4P"), "27.5");
            contains("MC4P","count_text 3/3","title 2/4");
            assertAdviceLabel(read("MCBcheck"), "25");
            contains("MCBcheck","Your answer: at my limit","title 2/4");
        });
        s.check("history","W04.middle","Phone shows the answer for C and recalculates", () -> {
            assertAdviceLabel(read("MC5P"), "27.5");
            contains("MC5P","count_text 3/3","title 3/4");
            assertAdviceLabel(read("MCCcheck"), "25");
            contains("MCCcheck","Your answer: 1–2 more","title 3/4");
        });
        s.check("history","Q04.manual","Manual rating remains after two questions", () -> {
            contains("MCBcheck","Your answer: at my limit");
            contains("MCCcheck","Your answer: 1–2 more");
            contains("MCfinal","Finish workout?");
            contains("MCno","How did the last set go?","title 4/4");
        });
        s.check("history","W02.edited","Watch edit reaches phone history", () -> {
            contains("WD0pre","  25 kg","repeats_text 8");
            assertEquals("26 kg x 12 reps", field("Wchosen","tv_info"));
            contains("Q11result","108 reps of the expected 96 reps");
        });
        s.check("history","W04.plus","Phone shows 3+ for the third exercise", () -> {
            contains("MD5P","count_text 3/3","title 3/4");
            assertAdviceLabel(read("MDCcheck"), "27.5");
            contains("MDCcheck","Your answer: 3+ more","title 3/4");
        });
        s.check("history","Q06.final","The prompt precedes confirmation and NO preserves the answer", () -> {
            ordered("M15final","M15confirm","M15no","M15again","M15result");
            contains("M15final","How many more","25 kg");
            contains("M15confirm","Finish workout?");
            contains("M15no","Your answer: at my limit");
            contains("M15again","Are you sure you want to finish");
            assertFalse(read("M15again").contains("How many more"));
        });
        s.check("history","Q08.return","Question remains available after resume", () -> {
            ordered("M15ask","M15return","M15hold","M15confirm");
            for (String frame : new String[]{"M15ask","M15return","M15hold"})
                contains(frame,"How many more","Last set, 25 kg");
        });
        s.check("history","X01.phone","T2 starts from 2/3 with no survey on its first set", () -> {
            ordered("Nresult","Xstart","Xp1pre","Xp13","Xpnext","Xresult");
            contains("Xp1pre","title 2/4","count_text 2/3");
            contains("Xp13","count_text 3/3");
            contains("Xpnext","title 3/4");
            assertFalse(read("Xpnext").contains("How many more"));
        });
        s.check("history","X02.sessions","Two executions within twelve hours with different answers", () -> {
            ordered("M15no","M15result","T15open","T15first","T152","T153","T153rated","T2changed","T2result");
            contains("M15no","Your answer: at my limit","count_text 3/3");
            contains("T15first","count_text 4/3");
            contains("T152","count_text 5/3");
            contains("T153rated","Your answer: 3+ more","count_text 6/3");
            contains("T2changed","Your answer: 1–2 more");
            for (String frame : new String[]{"M15result","T2result"})
                contains(frame,"15 workout day","24 reps of the expected 24 reps");
        });
        s.check("history","T03.compensation","Rest includes time spent on the question", () -> {
            var elapsed = ordered("SS53","SSquestion","SSDpre");
            contains("SSquestion","How many more");
            assertEquals("1:00", field("SS53","timer_text"));
            int remaining = restSeconds("SSDpre");
            assertEquals(60, remaining + elapsed.toMillis() / 1000.0, 2.0);
        });
        s.check("history","K14.secondTwo","Two missed reps on step two reduce remaining weights", () -> {
            contains("P9s1end","20 kg x 8 reps", "count_text 2/4");
            contains("P9why1","Steps: 20 · 20 · 18 · 16 kg", "8 of 10");
        });
        for (String locale : "ru en ar de pl it pt-BR".split(" ")) {
            s.check("history","L01.lb-" + locale, "Light theme export, 55.1 lb and resolved strings",
                    () -> localized("light" + locale));
        }
        s.check("history","L01.timer", "Timer button follows in-app language", () -> {
            assertEquals("Begin", field("en_ex", "begin_timer"));
            var untranslated = new java.util.ArrayList<String>();
            for (String code : "ru ar de es es-419 fr id it ja ko nl pl pt-BR pt-PT th tr vi zh-Hans".split(" "))
                if (field(code + "_ex","begin_timer").equals("Begin")) untranslated.add(code);
            assertTrue(untranslated.isEmpty(), "English timer in " + untranslated);
        });
        for (String locale : "ru en ar de es es-419 fr id it ja ko nl pl pt-BR pt-PT th tr vi zh-Hans".split(" ")) {
            s.check("history","L01." + locale, "Five surfaces with resolved strings and correct weight",
                    () -> localized(locale));
        }
    }

    private java.time.Duration ordered(String... frames) throws Exception {
        Path timeline = Path.of(Devices.required("AW_OBSERVATIONS")).resolveSibling("timeline.txt");
        if (!Files.isRegularFile(timeline)) throw new TestAbortedException("Missing timeline");
        var times = new java.util.HashMap<String,java.time.LocalDateTime>();
        for (var line : Files.readAllLines(timeline)) {
            String[] parts = line.split(" ", 2);
            if (parts.length == 2) times.put(parts[1],java.time.LocalDateTime.parse(parts[0]));
        }
        for (String frame : frames) assertNotNull(times.get(frame), "Missing time for " + frame);
        for (int i = 1; i < frames.length; i++)
            assertTrue(times.get(frames[i]).isAfter(times.get(frames[i-1])), "Unexpected observation order");
        var elapsed = java.time.Duration.between(times.get(frames[0]), times.get(frames[frames.length-1]));
        assertTrue(elapsed.compareTo(java.time.Duration.ofHours(12)) < 0);
        return elapsed;
    }

    private void localized(String locale) throws Exception {
        String prefix = locale + "_";
        for (String suffix : new String[]{"day","ex","settings","reason","question"}) {
            String data = read(prefix + suffix);
            assertFalse(Pattern.compile("\\{(?:W|P|L|U[123])}|%(?:[0-9]+\\$)?s").matcher(data).find(), suffix);
            if (suffix.equals("settings")) assertTrue(data.contains("item_language"));
            else {
                String labels = data.replaceAll("(?m)^[0-9]+,[0-9]+ ", "");
                String expected = locale.startsWith("light") ? "55[.,]1|٥٥٫١" : "25|٢٥";
                assertTrue(Pattern.compile(expected).matcher(labels).find(), "Unexpected mass on " + suffix);
            }
        }
        assertNotEquals(read(prefix + "reason"), read(prefix + "question"));
        if (!locale.equals("en") && !locale.equals("lighten")) {
            assertFalse(read(prefix + "reason").contains("How we worked it out"));
            assertFalse(read(prefix + "question").contains("How many more reps"));
        }
    }

    private void pyramid(String name, int[] reps, int[] kg) throws Exception {
        for (int i = 0; i < 4; i++) {
            String step = name + "s" + i + (i + 1) + "in";
            assertEquals(i + "/4", field(step,"count_text"));
            assertEquals(String.valueOf(reps[i]), field(step,"repeats"));
            assertEquals(String.valueOf(kg[i]), field(step,"value"));
        }
        contains(name + "final", "Finish workout?");
        contains(name + "result", "35 reps of the expected 36 reps");
    }
}
