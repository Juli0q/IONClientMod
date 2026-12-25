package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.IonGameProtocol;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class GameWidgetsTest {

    private static final long NOW = 1_000_000;

    @After
    public void reset() {
        IonGameInfo.clear();
        HudLayout.resetOptions();
    }

    private static List<String> lines(boolean editing) {
        List<String> shown = new ArrayList<>();
        for (HudText.Line line : HudText.events(NOW, editing)) {
            shown.add(line.prefix + line.value + line.suffix);
        }
        return shown;
    }

    private static void timers(int count) {
        for (int index = 1; index <= count; index++) {
            IonGameInfo.handle(IonGameProtocol.timer("t" + index, "Wave " + index, index * 1000, 90000, false), NOW);
        }
    }

    @Test
    public void onlyTheNextEventIsShownUnlessTheListIsChosen() {
        timers(2);
        assertEquals(Collections.singletonList("Wave 1: 1s"), lines(false));
        HudLayout.setOption(HudWidget.EVENTS, HudOption.EVENTS_SHOWN, 1);
        assertEquals(Arrays.asList("Wave 1: 1s", "Wave 2: 2s"), lines(false));
    }

    @Test
    public void theListStaysShort() {
        timers(9);
        HudLayout.setOption(HudWidget.EVENTS, HudOption.EVENTS_SHOWN, 1);
        assertEquals(HudText.MOST_EVENTS, lines(false).size());
    }

    @Test
    public void withoutEventsOnlyTheEditorShowsSomething() {
        assertEquals(Collections.emptyList(), lines(false));
        assertEquals(1, lines(true).size());
    }

    @Test
    public void timeLeftIsInSecondsThenInMinutes() {
        assertEquals("1s", HudText.timeLeft(1));
        assertEquals("1s", HudText.timeLeft(1000));
        assertEquals("2s", HudText.timeLeft(1001));
        assertEquals("59s", HudText.timeLeft(59000));
        assertEquals("1:00", HudText.timeLeft(59001));
        assertEquals("4:05", HudText.timeLeft(245000));
    }

    @Test
    public void theEditorShowsSampleResourcesAndTheGameOnlyRealOnes() {
        assertEquals(Collections.emptyList(), ResourceCounter.items(false));
        assertEquals(3, ResourceCounter.items(true).size());
        IonGameInfo.handle(IonGameProtocol.resources(Collections.singletonList("minecraft:paper")), NOW);
        assertEquals(Collections.singletonList("minecraft:paper"), ResourceCounter.items(false));
        assertEquals(Collections.singletonList("minecraft:paper"), ResourceCounter.items(true));
    }

    @Test
    public void resourcesAreArrangedByTheirOwnLayoutSetting() {
        int[] notes = {6, 12};
        assertEquals(16 + 2 + 12, new ArmorLayout(HudWidget.RESOURCES, notes).width);
        HudLayout.setOption(HudWidget.RESOURCES, HudOption.DIRECTION, 1);
        assertEquals(16 * 2 + 2, new ArmorLayout(HudWidget.RESOURCES, notes).width);
        assertEquals(16 + 2 + 12, new ArmorLayout(HudWidget.ARMOR, notes).width);
    }

    private static List<String> bowStats(boolean editing) {
        List<String> shown = new ArrayList<>();
        for (HudText.Line line : HudText.bowStats(editing)) {
            shown.add(line.prefix + line.value + line.suffix);
        }
        return shown;
    }

    @Test
    public void bowStatsAreAccuracyStreakAndLongestShot() {
        IonGameInfo.handle(IonGameProtocol.stats(5, 2, 40, 17, 412, 3), NOW);
        assertEquals(Arrays.asList("Accuracy: 43% (17/40)", "Streak: 3", "Longest: 41.2m"), bowStats(false));
    }

    @Test
    public void bowStatsBeforeTheFirstShotHaveNothingToDivide() {
        IonGameInfo.handle(IonGameProtocol.stats(0, 0, 0, 0, 0, 0), NOW);
        assertEquals(Arrays.asList("Accuracy: -", "Streak: 0", "Longest: -"), bowStats(false));
    }

    @Test
    public void bowStatsAreOnlyInTheEditorOutsideARound() {
        assertEquals(Collections.emptyList(), bowStats(false));
        assertEquals(3, bowStats(true).size());
    }
}
