package de.ionnetwork.client.capes;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class IonCapeCacheTest {

    private static final UUID ALEX = UUID.fromString("11111111-2222-4333-8444-555555555555");
    private static final UUID STEVE = UUID.fromString("66666666-7777-4888-9999-aaaaaaaaaaaa");
    private static final UUID NOOR = UUID.fromString("bbbbbbbb-cccc-4ddd-8eee-ffffffffffff");
    private static final int ALL = 0b111;

    /** What each source answers: an image, null for "no cape", or an exception to throw. */
    private final Map<IonCapeSource, Object> answers = new EnumMap<>(IonCapeSource.class);
    private final List<String> asked = new ArrayList<>();
    private final Queue<Runnable> pending = new ArrayDeque<>();
    private final List<IonCapeCache.Cape> dropped = new ArrayList<>();
    private long now = 1_000_000L;
    private int sources = ALL;

    private IonCapeCache cache(int capacity) {
        IonCapeCache cache = new IonCapeCache((source, id, name) -> {
            asked.add(source + ":" + name);
            Object answer = answers.get(source);
            if (answer instanceof Exception) {
                throw (Exception) answer;
            }
            return (IonCapeImage) answer;
        }, pending::add, () -> now, () -> sources, capacity);
        cache.onDrop(dropped::add);
        return cache;
    }

    private IonCapeCache cache() {
        return cache(64);
    }

    private void runPending() {
        while (!pending.isEmpty()) {
            pending.remove().run();
        }
    }

    private static IonCapeImage image() {
        return IonCapeImage.fit(new int[46 * 22], 46, 22);
    }

    @Test
    public void nothingIsKnownUntilTheAnswerArrives() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();

        assertNull(cache.lookup(ALEX, "Alex"));
        runPending();

        assertNotNull(cache.lookup(ALEX, "Alex"));
    }

    @Test
    public void sourcesAreAskedInOrderUntilOneHasACape() {
        IonCapeImage cloak = image();
        answers.put(IonCapeSource.LABYMOD, cloak);
        IonCapeCache cache = cache();

        cache.lookup(ALEX, "Alex");
        runPending();

        IonCapeCache.Cape cape = cache.lookup(ALEX, "Alex");
        assertEquals(IonCapeSource.LABYMOD, cape.source);
        assertSame(cloak, cape.image);
        assertEquals(Arrays.asList("OPTIFINE:Alex", "LABYMOD:Alex"), asked);
    }

    @Test
    public void aPlayerIsAskedAboutOnceHoweverOftenTheyAreDrawn() {
        IonCapeCache cache = cache();

        cache.lookup(ALEX, "Alex");
        cache.lookup(ALEX, "Alex");
        assertEquals(1, pending.size());
        runPending();
        cache.lookup(ALEX, "Alex");

        assertEquals(0, pending.size());
        assertEquals(3, asked.size());
    }

    @Test
    public void aPlayerWithoutACapeIsAskedAboutAgainLater() {
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        asked.clear();

        now += IonCapeCache.REFRESH_MILLIS - 1;
        cache.lookup(ALEX, "Alex");
        assertEquals(0, pending.size());

        now += 1;
        cache.lookup(ALEX, "Alex");
        runPending();
        assertEquals(3, asked.size());
    }

    @Test
    public void theOldCapeStaysWhileItIsCheckedAgain() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        IonCapeCache.Cape first = cache.lookup(ALEX, "Alex");

        now += IonCapeCache.REFRESH_MILLIS;
        answers.put(IonCapeSource.OPTIFINE, image());
        assertSame(first, cache.lookup(ALEX, "Alex"));
        runPending();

        IonCapeCache.Cape second = cache.lookup(ALEX, "Alex");
        assertNotSame(first, second);
        assertEquals(Collections.singletonList(first), dropped);
    }

    @Test
    public void aCapeThatWasTakenOffGoesAway() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        IonCapeCache.Cape cape = cache.lookup(ALEX, "Alex");

        now += IonCapeCache.REFRESH_MILLIS;
        answers.clear();
        cache.lookup(ALEX, "Alex");
        runPending();

        assertNull(cache.lookup(ALEX, "Alex"));
        assertEquals(Collections.singletonList(cape), dropped);
    }

    @Test
    public void aFailedLookupIsRetriedSoon() {
        for (IonCapeSource source : IonCapeSource.values()) {
            answers.put(source, new IOException("unreachable"));
        }
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        assertNull(cache.lookup(ALEX, "Alex"));

        now += IonCapeCache.RETRY_MILLIS - 1;
        cache.lookup(ALEX, "Alex");
        assertEquals(0, pending.size());

        now += 1;
        cache.lookup(ALEX, "Alex");
        assertEquals(1, pending.size());
    }

    @Test
    public void aFailingSourceDoesNotHideTheOthers() {
        answers.put(IonCapeSource.OPTIFINE, new IOException("unreachable"));
        answers.put(IonCapeSource.MINECRAFT_CAPES, image());
        IonCapeCache cache = cache();

        cache.lookup(ALEX, "Alex");
        runPending();

        assertEquals(IonCapeSource.MINECRAFT_CAPES, cache.lookup(ALEX, "Alex").source);
    }

    @Test
    public void aCapeIsKeptWhenCheckingItAgainFails() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        IonCapeCache.Cape cape = cache.lookup(ALEX, "Alex");

        now += IonCapeCache.REFRESH_MILLIS;
        answers.put(IonCapeSource.OPTIFINE, new IOException("unreachable"));
        cache.lookup(ALEX, "Alex");
        runPending();

        assertSame(cape, cache.lookup(ALEX, "Alex"));
        assertEquals(Collections.emptyList(), dropped);
    }

    @Test
    public void aSourceThatFailedIsLeftAloneForAWhile() {
        // One dead service must not cost every player in a lobby a timeout.
        answers.put(IonCapeSource.OPTIFINE, new IOException("unreachable"));
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        asked.clear();

        cache.lookup(STEVE, "Steve");
        runPending();
        assertEquals(Arrays.asList("LABYMOD:Steve", "MINECRAFT_CAPES:Steve"), asked);

        asked.clear();
        now += IonCapeCache.RETRY_MILLIS;
        cache.lookup(STEVE, "Steve");
        runPending();
        assertEquals("OPTIFINE:Steve", asked.get(0));
    }

    @Test
    public void sourcesThatAreOffAreNotAsked() {
        sources = 1 << IonCapeSource.LABYMOD.ordinal();
        IonCapeCache cache = cache();

        cache.lookup(ALEX, "Alex");
        runPending();

        assertEquals(Collections.singletonList("LABYMOD:Alex"), asked);
    }

    @Test
    public void nobodyIsAskedWhenEverySourceIsOff() {
        sources = 0;
        IonCapeCache cache = cache();

        assertNull(cache.lookup(ALEX, "Alex"));

        assertEquals(0, pending.size());
    }

    @Test
    public void changingTheSourcesStartsOver() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");
        runPending();
        IonCapeCache.Cape cape = cache.lookup(ALEX, "Alex");

        sources = 1 << IonCapeSource.LABYMOD.ordinal();

        assertNull(cache.lookup(ALEX, "Alex"));
        assertEquals(Collections.singletonList(cape), dropped);
        runPending();
        assertEquals("LABYMOD:Alex", asked.get(asked.size() - 1));
    }

    @Test
    public void anAnswerFromBeforeTheSourcesChangedIsThrownAway() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache();
        cache.lookup(ALEX, "Alex");

        sources = 1 << IonCapeSource.LABYMOD.ordinal();
        cache.lookup(STEVE, "Steve");
        runPending();

        assertNull(cache.lookup(ALEX, "Alex"));
    }

    @Test
    public void npcsAreNotLookedUp() {
        IonCapeCache cache = cache();

        // Servers give NPCs version 2 UUIDs; offline-mode players have version 3.
        assertNull(cache.lookup(UUID.fromString("11111111-2222-2333-8444-555555555555"), "Shop"));
        assertNull(cache.lookup(UUID.nameUUIDFromBytes("OfflinePlayer:Alex".getBytes()), "Alex"));
        assertNull(cache.lookup(ALEX, ""));
        assertNull(cache.lookup(ALEX, "\u00a78[NPC] 1a2b"));
        assertNull(cache.lookup(ALEX, "NameThatIsFarTooLong"));
        assertNull(cache.lookup(ALEX, null));
        assertNull(cache.lookup(null, "Alex"));

        assertEquals(0, pending.size());
    }

    @Test
    public void theLongestUnseenPlayerMakesRoom() {
        answers.put(IonCapeSource.OPTIFINE, image());
        IonCapeCache cache = cache(2);
        cache.lookup(ALEX, "Alex");
        cache.lookup(STEVE, "Steve");
        runPending();
        IonCapeCache.Cape alex = cache.lookup(ALEX, "Alex");
        IonCapeCache.Cape steve = cache.lookup(STEVE, "Steve");
        cache.lookup(ALEX, "Alex");

        cache.lookup(NOOR, "Noor");
        runPending();

        assertEquals(Collections.singletonList(steve), dropped);
        assertSame(alex, cache.lookup(ALEX, "Alex"));
    }
}
