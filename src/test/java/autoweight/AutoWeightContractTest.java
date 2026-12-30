package autoweight;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AutoWeightContractTest {
    @Test void firstMissMustDropExactlyOneStep() {
        LiveChecks.assertNextDumbbell(20, new int[]{9}, 18);
        for (double bad : new double[]{15, 16, 19, 20, 22}) {
            assertThrows(AssertionError.class, () -> LiveChecks.assertNextDumbbell(20, new int[]{9}, bad));
        }
    }

    @Test void laterSetsHaveDifferentThresholds() {
        LiveChecks.assertNextDumbbell(14, new int[]{10, 9}, 14);
        LiveChecks.assertNextDumbbell(20, new int[]{10, 8}, 18);
        LiveChecks.assertNextDumbbell(12, new int[]{10, 10, 8}, 12);
        LiveChecks.assertNextDumbbell(20, new int[]{10, 10, 7}, 18);
        assertThrows(AssertionError.class, () -> LiveChecks.assertNextDumbbell(20, new int[]{10, 9}, 18));
        assertThrows(AssertionError.class, () -> LiveChecks.assertNextDumbbell(20, new int[]{10, 10, 7}, 20));
    }

    @Test void dumbbellGridChangesAtTenKg() {
        LiveChecks.assertNextDumbbell(10, new int[]{9}, 9);
        LiveChecks.assertNextDumbbell(12, new int[]{9}, 10);
        assertThrows(AssertionError.class, () -> LiveChecks.assertNextDumbbell(10, new int[]{9}, 8));
    }

    @Test void exactLabelExcludesSuffixesAndRecordedSets() {
        Observations.assertAdviceLabel("100,90  27.5 kg*\n10,10 title 2/4", "27.5");
        Observations.assertAdviceLabel("100,90 weight 27.5 kg", "27.5");
        for (String invalid : new String[]{"127.5 kg", "27.5 kg x 10 reps", "27x5 kg", "27.5 lbs", "3x10x27.5 kg"}) {
            assertThrows(AssertionError.class, () -> Observations.assertAdviceLabel("100,90  " + invalid, "27.5"));
        }
    }

    @Test void matchingNumbersDoNotIdentifyTheExercise() {
        String card = "Bench press\n20\nkg\n10\n0/4";
        LiveChecks.assertWatchExercise(card, "Bench press");
        assertThrows(AssertionError.class, () -> LiveChecks.assertWatchExercise(card, "Press"));
        assertThrows(AssertionError.class, () -> LiveChecks.assertWatchExercise(card, "Squat"));
    }

    @Test void ratingsAndStatusMustNotBeTruncated() {
        ApiChecks.assertNumber(1, 1L, "rating");
        ApiChecks.assertNumber(204, 204.0, "status");
        assertThrows(AssertionError.class, () -> ApiChecks.assertNumber(1, 1.9, "rating"));
        assertThrows(AssertionError.class, () -> ApiChecks.assertNumber(0, -0.5, "rating"));
        assertThrows(AssertionError.class, () -> ApiChecks.assertNumber(1, 4294967297L, "rating"));
        assertThrows(AssertionError.class, () -> ApiChecks.assertNumber(204, 204.9, "status"));
        assertThrows(AssertionError.class, () -> ApiChecks.assertNumber(1, "1", "rating"));
    }

    private static Map<String, Object> advice() {
        var set = new HashMap<String, Object>();
        set.put("moment", "start");
        set.put("version", "final-2");
        set.put("reason", "hold_no_history");
        for (String field : new String[]{"weight", "plan_weight", "plan_reps", "actualKg"}) {
            int value = field.equals("plan_reps") ? 10 : 20;
            set.put("expected_" + field, value);
            set.put(field, (double) value);
        }
        return set;
    }

    @Test void requiredAdviceMetadataCannotBeNullOrBlank() {
        ApiChecks.assertAdvice("start", advice());
        for (String field : new String[]{"version", "reason"}) {
            var set = advice();
            set.remove(field);
            assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
            for (Object bad : new Object[]{null, "", "  ", "null", false}) {
                set.put(field, bad);
                assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
            }
        }
    }

    @Test void nullPlanRequiresAnExplicitNullBaseline() {
        var set = advice();
        set.put("plan_weight", null);
        assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
        set.put("expected_plan_weight", null);
        ApiChecks.assertAdvice("start", set);
        set.remove("plan_weight");
        assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
        set.remove("expected_plan_weight");
        assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
    }

    @Test void adviceIsSeparateFromLoggedWeight() {
        var set = advice();
        set.put("actualKg", 25);
        assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("start", set));
        set.put("expected_actualKg", 25);
        ApiChecks.assertAdvice("start", set);
        assertThrows(AssertionError.class, () -> ApiChecks.assertAdvice("set", set));
    }
}
