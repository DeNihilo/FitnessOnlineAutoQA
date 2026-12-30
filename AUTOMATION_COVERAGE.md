# Автовес · карта тестов

Путь к каждому Java-классу приведён от корня проекта. Карта содержит исходные идентификаторы и проверки, доступные через профиль Maven. Отдельные отчёты, данные тестового окружения и снимки экранов хранятся вне Git. Условия и команды приведены в [инструкции](README_AUTOWEIGHT.md).

Укажите ID через `-Daw.id=K06` или полное имя проверки через `-Daw.variant=phone.K06.series-9`. Вариант history читает сохранённые наблюдения. Для api нужен разрешённый экспорт клиентского обмена. Пустая выборка завершается ошибкой.

| ID | Метод | Проверка |
|---|---|---|
| A01 | — | Ручной маршрут |
| A02 | — | Ручной маршрут |
| A03 | — | Ручной маршрут |
| A04 | [LiveChecks.toggle](src/test/java/autoweight/LiveChecks.java) | phone.A04.switch — One global switch, hide and restore unrecorded advice |
| A06 | — | Ручной маршрут |
| A07 | [ApiChecks.register](src/test/java/autoweight/ApiChecks.java) | api.A07.profile — Stored flag agrees with UI, absent/null means enabled |
| A08 | [Observations.register](src/test/java/autoweight/Observations.java) | history.A08.disabled — Subscriber preference survives restart and subsequent sign-in<br>history.A08.enabled — Subscriber preference survives restart and subsequent sign-in |
| A10 | — | Ручной маршрут |
| B01 | [ApiChecks.register](src/test/java/autoweight/ApiChecks.java) | api.B01.config — Core 2 response and feature availability |
| B02 | — | Ручной маршрут |
| B03 | — | Ручной маршрут |
| B04 | — | Ручной маршрут |
| B16 | [Observations.register](src/test/java/autoweight/Observations.java) | history.B16.course — Restore the original course after switching test users |
| W01 | — | Ручной маршрут |
| H01 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H01.new — 3x10 at 25 kg, first-time reason |
| H02 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H02.sameTarget — Restored rep goal uses matching history over a more recent different goal |
| H03 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H03.changedWeight — A missed set must not be described as a clean run at that weight |
| H05 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H05.replacement — Replaced and original exercises keep their own weights |
| H11 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H11.manual — The actual set can differ from its advice |
| F01 | — | Ручной маршрут |
| F02 | [LiveChecks.position](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.F02.forecast — Next time only after completion or exit<br>phone.F02.position — Correct caption and input for this stage |
| F03 | [LiveChecks.manual](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.F03.blur — Clear and blur does not refill<br>history.F03.keyboard — Manual set saved as entered<br>history.F03.ring — Repetition ring applies 60 kg and 10 reps without saving<br>history.F03.watchUpdate — An incoming set preserves a 33 kg phone draft<br>phone.F03.repetitionRing — Repetition ring fills expected reps and suggested weight<br>phone.F03.setRing — Set ring fills the suggested weight |
| F04 | [Observations.register](src/test/java/autoweight/Observations.java) | history.F04.N33 — Retain the manual equivalent of 33 kg instead of adopting the 60 kg suggestion<br>history.F04.Re33 — Retain the manual equivalent of 33 kg instead of adopting the 60 kg suggestion<br>history.F04.stability — Three unit switches and a page change do not accumulate drift |
| F06 | [LiveChecks.roundTrip](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.F06.conversion — 21.25 kg, 20 kg and 225 lb<br>phone.F06.roundtrip — Manual kg draft survives unit switches at display precision |
| F07 | [Observations.register](src/test/java/autoweight/Observations.java) | history.F07.comment — Comment only preserves 21.25 kg |
| F09 | [LiveChecks.sheet](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.F09.IIlin — Details from both targets and return to the same set after three dismissals<br>history.F09.IIpyr — Details from both targets and return to the same set after three dismissals<br>phone.F09.explanation — Exercise, reason, calculation and dismissal |
| W02 | [LiveChecks.watchValues](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.W02.edited — Watch edit reaches phone history<br>wear.W02.values — Weight, reps and set count on watch |
| W07 | [LiveChecks.sameCurrent](src/test/java/autoweight/LiveChecks.java) | pair.W07.current — Same kg, reps and counter before the next set |
| W08 | — | Ручной маршрут |
| B06 | [ApiChecks.register](src/test/java/autoweight/ApiChecks.java) | api.B06.set — 201, actual and advice linked to pre-save values<br>api.B06.start — 201, actual and advice linked to pre-save values |
| B07 | — | Ручной маршрут |
| B08 | — | Ручной маршрут |
| R01 | [Observations.register](src/test/java/autoweight/Observations.java) | history.R01.entry — Input retains weight, countdown and set on a long history |
| K04 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K04.growth — Growth follows two completed days<br>history.K04.twoDays — Clean runs and late misses allow growth, an early miss does not |
| K05 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K05.reps — Two series with two extra reps on the final set increase the advice one step |
| K06 | [LiveChecks.series](src/test/java/autoweight/LiveChecks.java), [Observations.adjustment](src/test/java/autoweight/Observations.java) | history.K06.first9 — 20 to 18 kg<br>history.K06.second8 — 20 to 18 kg<br>history.K06.second9 — Hold 14 kg<br>history.K06.third7 — 20 to 18 kg<br>history.K06.third8 — Hold 12 kg<br>phone.K06.series-10-10-7 — Check next dumbbell weight for 10-10-7<br>phone.K06.series-10-10-8 — Check next dumbbell weight for 10-10-8<br>phone.K06.series-10-8 — Check next dumbbell weight for 10-8<br>phone.K06.series-10-9 — Check next dumbbell weight for 10-9<br>phone.K06.series-9 — Check next dumbbell weight for 9 |
| K07 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K07.hold — No immediate increase after overshoot or a reduction<br>history.K07.noGrowth — A short set reduces the load, excess reps cannot increase it mid-session |
| K08 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K08.raised — Eight of ten on the first higher load brings the previous load back |
| K09 | — | Ручной маршрут |
| K10 | — | Ручной маршрут |
| K12 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K12.bar — Bar weight converts in both units |
| T01 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T01.extra — Extended timer starts after a short set and continues at exit |
| T02 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T02.final — 90 seconds despite a 60-second plan |
| T03 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T03.compensation — Rest includes time spent on the question<br>history.T03.expired — No countdown restarts after the question outlasts rest<br>history.T03.short — 90 second rest counts time spent answering |
| T04 | [Observations.adjustment](src/test/java/autoweight/Observations.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.T04.control — Without advice the planned minute applies even after 10 of 12<br>history.T04.intermediate — 150, 150, 180, then 150 seconds |
| T05 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T05.badge — Extra 30 s shown in the sheet and on the timer |
| T06 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T06.longPlan — Four-minute planned rest survives changes in performance |
| W03 | — | Ручной маршрут |
| B13 | — | Ручной маршрут |
| K16 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K16.partner — Distinct partner counters and recommendations |
| T07 | [Observations.register](src/test/java/autoweight/Observations.java) | history.T07.rounds — Only the second partner starts rest<br>history.T07.rounds — Rest starts only at the end of each superset round in both sessions |
| Q01 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q01.SSquestion — Last set and three answer options<br>history.Q01.W21question — Last set and three answer options<br>history.Q01.W23question — Last set and three answer options<br>history.Q01.extra — Show the correct last set and choices when the last set exceeds plan |
| Q03 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q03.extra — Adding a fourth set preserves the previous answer |
| Q04 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q04.manual — Manual rating remains after two questions |
| Q05 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q05.pair — Superset prompts are associated with B and C only |
| Q06 | [Observations.ordered](src/test/java/autoweight/Observations.java) | history.Q06.final — The prompt precedes confirmation and NO preserves the answer |
| Q07 | — | Ручной маршрут |
| Q08 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q08.resume — Resume two successive transitions with one correctly named prompt each<br>history.Q08.return — Question remains available after resume |
| Q10 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q10.change — An edited answer changes the forecast and retains the sets<br>history.Q10.three — Three answers with corresponding forecasts |
| Q11 | [Observations.register](src/test/java/autoweight/Observations.java) | history.Q11.delay — Prompt present after 16 seconds and reopened |
| W04 | [Observations.register](src/test/java/autoweight/Observations.java) | history.W04.duration — Three wear confirmations last about 1.5 s each<br>history.W04.middle — Phone shows the answer for C and recalculates<br>history.W04.none — Phone shows the answer for B and recalculates<br>history.W04.plus — Phone shows 3+ for the third exercise |
| W06 | — | Ручной маршрут |
| B09 | [ApiChecks.register](src/test/java/autoweight/ApiChecks.java) | api.B09.rating0 — 204 and correct latest set for answer 0<br>api.B09.rating1 — 204 and correct latest set for answer 1<br>api.B09.rating2 — 204 and correct latest set for answer 2 |
| B15 | — | Ручной маршрут |
| H07 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H07.reports — Two separate results and totals |
| H12 | [Observations.register](src/test/java/autoweight/Observations.java) | history.H12.dayReset — Reset a disposable day and keep the three recorded sets in history<br>history.H12.edit — One edited value survives with the same counter |
| X01 | [Observations.register](src/test/java/autoweight/Observations.java) | history.X01.phone — T2 starts from 2/3 with no survey on its first set |
| X02 | [Observations.ordered](src/test/java/autoweight/Observations.java) | history.X02.sessions — Two executions within twelve hours with different answers |
| X03 | [Observations.register](src/test/java/autoweight/Observations.java) | history.X03.skip — After a skipped question ask again only on the third new set |
| X04 | [Observations.register](src/test/java/autoweight/Observations.java) | history.X04.answer-1 — A clean second session allows a rating after a miss at 50 kg<br>history.X04.answer-2 — A clean second session allows a rating after a miss at 50 kg<br>history.X04.answer-3 — A clean second session allows a rating after a miss at 50 kg |
| X06 | [Observations.register](src/test/java/autoweight/Observations.java) | history.X06.change — Extra answer changed and final test set removed |
| W13 | [Observations.register](src/test/java/autoweight/Observations.java) | history.W13.phone — Four sequential removals |
| W14 | — | Ручной маршрут |
| B12 | — | Ручной маршрут |
| B14 | [Observations.register](src/test/java/autoweight/Observations.java) | history.B14.alternative — Two fresh targeted courses, matched replacement and completed first days |
| K02 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K02.band — No weight or advice on banded row<br>history.K02.cardio — No weight advice on timed controls |
| K13 | [LiveChecks.steps](src/test/java/autoweight/LiveChecks.java), [Observations.pyramid](src/test/java/autoweight/Observations.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.K13.explanation — Distinct planned weights are not described as repeated<br>history.K13.falling — 6/8/10/12 plan with decreasing load<br>history.K13.mixed — Non-monotone reps are recognized<br>history.K13.progression — Plan on first visit, increased steps after two completions<br>history.K13.rising — 12/10/8/6 plan, four ascending loading steps<br>phone.K13.steps — Four recommended steps, current field and explanation |
| K14 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K14.first — One missed rep on step one reduces remaining weights<br>history.K14.second — One missed rep on step two keeps weights<br>history.K14.secondTwo — Two missed reps on step two reduce remaining weights<br>history.K14.thirdThree — Three missed reps reduce the final step and next workout |
| K15 | [Observations.register](src/test/java/autoweight/Observations.java) | history.K15.blank — Unchanged blank first step gains a suggestion only after history<br>history.K15.linear — First weight inferred from prior linear history<br>history.K15.previous — Blank initial weight uses prior forecast for this exercise |
| F08 | [Observations.register](src/test/java/autoweight/Observations.java) | history.F08.locale-de — Edited minutes and seconds survive a language change<br>history.F08.locale-fr — Edited minutes and seconds survive a language change<br>history.F08.locale-ru — Edited minutes and seconds survive a language change<br>history.F08.minutes — Cardio 5 minutes, edit to 6<br>history.F08.seconds — Stopped timer populates 7 seconds, manual edit keeps 12 |
| R03 | [Observations.register](src/test/java/autoweight/Observations.java) | history.R03.disabled — Mixed day with a replaced exercise, no adaptation, cancel then finish<br>history.R03.free — Non-subscriber follows the plan through all six positions<br>history.R03.summary — Strength, cardio, timed, pyramid and superset in one result |
| R02 | — | Ручной маршрут |
| A05 | [Observations.register](src/test/java/autoweight/Observations.java) | history.A05.straight — Unsubscribed workout preserves three 15 kg sets and both totals<br>history.A05.subscriberOnly — Tapping the subscription-only control leaves it unchanged |
| F05 | [LiveChecks.recordThousand](src/test/java/autoweight/LiveChecks.java), [LiveChecks.workout](src/test/java/autoweight/LiveChecks.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.F05.local.de.L — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.local.de.P — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.local.fr.L — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.local.fr.P — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.local.ru.L — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.local.ru.P — Keep 1000 in the saved plan and the reopened set editor<br>history.F05.pyramid — All four plan inputs and saved set retain 1000<br>history.F05.reopen-de — Reopen 1000 in both plan types and set editors<br>history.F05.reopen-fr — Reopen 1000 in both plan types and set editors<br>history.F05.reopen-ru — Reopen 1000 in both plan types and set editors<br>phone.F05.linear — 1000 kg survives a saved straight plan<br>phone.F05.record — Record and reopen 1000 kg in a fresh day |
| F10 | [Observations.chip](src/test/java/autoweight/Observations.java) | history.F10.down — Pink reduction inside sheet<br>history.F10.steady — Neutral hold inside sheet<br>history.F10.up — Teal increase inside sheet |
| F11 | [Observations.register](src/test/java/autoweight/Observations.java) | history.F11.Ccenter — Subscription sheet with 60 to 70 kg example and dismissal<br>history.F11.Cleft — Subscription sheet with 60 to 70 kg example and dismissal<br>history.F11.Clightsheet — Subscription sheet with 60 to 70 kg example and dismissal<br>history.F11.Clocksymbol — Subscription sheet with 60 to 70 kg example and dismissal<br>history.F11.Cright — Subscription sheet with 60 to 70 kg example and dismissal |
| W05 | — | Ручной маршрут |
| L01 | [LiveChecks.exerciseLabels](src/test/java/autoweight/LiveChecks.java), [Observations.localized](src/test/java/autoweight/Observations.java), [Observations.register](src/test/java/autoweight/Observations.java) | history.L01.ar — Five surfaces with resolved strings and correct weight<br>history.L01.de — Five surfaces with resolved strings and correct weight<br>history.L01.en — Five surfaces with resolved strings and correct weight<br>history.L01.englishReason — Reason uses correct English agreement after late misses<br>history.L01.es — Five surfaces with resolved strings and correct weight<br>history.L01.es-419 — Five surfaces with resolved strings and correct weight<br>history.L01.fr — Five surfaces with resolved strings and correct weight<br>history.L01.id — Five surfaces with resolved strings and correct weight<br>history.L01.it — Five surfaces with resolved strings and correct weight<br>history.L01.ja — Five surfaces with resolved strings and correct weight<br>history.L01.ko — Five surfaces with resolved strings and correct weight<br>history.L01.lb-ar — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-de — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-en — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-it — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-pl — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-pt-BR — Light theme export, 55.1 lb and resolved strings<br>history.L01.lb-ru — Light theme export, 55.1 lb and resolved strings<br>history.L01.nl — Five surfaces with resolved strings and correct weight<br>history.L01.pl — Five surfaces with resolved strings and correct weight<br>history.L01.pt-BR — Five surfaces with resolved strings and correct weight<br>history.L01.pt-PT — Five surfaces with resolved strings and correct weight<br>history.L01.ru — Five surfaces with resolved strings and correct weight<br>history.L01.th — Five surfaces with resolved strings and correct weight<br>history.L01.timer — Timer button follows in-app language<br>history.L01.tr — Five surfaces with resolved strings and correct weight<br>history.L01.vi — Five surfaces with resolved strings and correct weight<br>history.L01.zh-Hans — Five surfaces with resolved strings and correct weight<br>phone.L01.exercise — No unresolved weight placeholders |
| L02 | — | Ручной маршрут |
| L03 | — | Ручной маршрут |
| L04 | — | Ручной маршрут |
| L05 | — | Ручной маршрут |
| L06 | — | Ручной маршрут |
| L07 | — | Ручной маршрут |
| L08 | [Observations.register](src/test/java/autoweight/Observations.java) | history.L08.entry — Both routes reach the same subscription benefit |
