package de.ionnetwork.client;

import de.ionnetwork.client.game.IonItemPhysics;
import de.ionnetwork.client.game.IonItemPhysics.Body;
import de.ionnetwork.client.game.IonItemPhysics.Box;
import de.ionnetwork.client.game.IonItemPhysics.Pose;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Item Physics: how dropped items tumble, land and pile up. */
public class IonItemPhysicsTest {

    private static final float PLATE = 0.03125F;
    private static final float BLOCK = 0.25F;
    private static final float NEAR = 0.005F;

    @Test
    public void itemsAlreadyOnTheGroundLieStillAtOnce() {
        Body body = new Body();
        body.advance(100.0F, 1, true, 0.0F, true);

        Pose pose = body.pose(plate(), 1, true, 1, 0);
        assertEquals(-90.0F, pose.tilt, 0.0F);
        assertEquals(PLATE / 2.0F, pose.y, NEAR);
    }

    @Test
    public void fallingItemsTumbleAndLandFlat() {
        for (int id = 1; id < 50; id++) {
            Body body = new Body();
            body.advance(0.0F, id, false, 0.5F, true);
            float before = body.pose(plate(), id, true, 1, 0).tilt;
            body.advance(1.0F, id, false, 0.5F, true);
            assertNotEquals(before, body.pose(plate(), id, true, 1, 0).tilt, 1.0F);

            for (float time = 1.0F; time < 40.0F; time += 0.3F) {
                body.advance(time, id, true, 0.0F, true);
            }
            assertEquals(PLATE / 2.0F, body.pose(plate(), id, true, 1, 0).y, NEAR);
        }
    }

    @Test
    public void theFrameRateDoesNotMatter() {
        Body slow = new Body();
        Body fast = new Body();
        slow.advance(0.0F, 3, false, 0.2F, false);
        fast.advance(0.0F, 3, false, 0.2F, false);
        for (int i = 1; i <= 10; i++) {
            slow.advance(i, 3, false, 0.2F, false);
        }
        for (int i = 1; i <= 80; i++) {
            fast.advance(i / 8.0F, 3, false, 0.2F, false);
        }
        assertEquals(slow.pose(block(), 3, false, 1, 0).tilt, fast.pose(block(), 3, false, 1, 0).tilt, 0.05F);
    }

    @Test
    public void tumblingNeverReachesIntoTheGround() {
        Body body = new Body();
        for (float time = 0.0F; time < 40.0F; time += 0.25F) {
            body.advance(time, 5, false, 0.3F, false);
            Pose pose = body.pose(block(), 5, false, 1, 0);
            double angle = Math.toRadians(pose.tilt);
            double corner = (Math.abs(Math.cos(angle)) + Math.abs(Math.sin(angle))) * BLOCK / 2.0;
            assertTrue(pose.y >= corner - 0.0001);
        }
    }

    @Test
    public void aStackOfPlatesIsAPile() {
        Body body = resting(8, true);
        for (int i = 1; i < 5; i++) {
            float step = body.pose(plate(), 8, true, 5, i).y - body.pose(plate(), 8, true, 5, i - 1).y;
            assertTrue(step >= PLATE && step < PLATE + NEAR);
        }
    }

    @Test
    public void blocksOfAStackDoNotTouch() {
        for (int id = 0; id < 40; id++) {
            for (int count = 2; count <= 5; count++) {
                Body body = resting(id, false);
                for (int a = 0; a < count; a++) {
                    for (int b = 0; b < a; b++) {
                        Pose one = body.pose(block(), id, false, count, a);
                        Pose other = body.pose(block(), id, false, count, b);
                        assertTrue(count + " blocks, " + a + " and " + b,
                                Math.abs(one.y - other.y) >= BLOCK || apart(one, other));
                    }
                }
            }
        }
    }

    @Test
    public void itemsOnOneSpotLieOnTopOfEachOther() {
        Body lower = resting(1, false);
        lower.pose(block(), 1, false, 1, 0);
        Body upper = resting(2, true);
        assertTrue(upper.looksBelow());
        assertFalse(upper.looksBelow());
        upper.restOn(lower.top());
        for (int i = 1; i < 30; i++) {
            upper.advance(i, 2, true, 0.0F, true);
        }
        assertEquals(BLOCK + PLATE / 2.0F, upper.pose(plate(), 2, true, 1, 0).y, NEAR);
        assertTrue(upper.looksBelow());
    }

    @Test
    public void theBodyBelongsToTheItem() {
        Object item = new Object();
        assertEquals(IonItemPhysics.body(item), IonItemPhysics.body(item));
        assertNotEquals(IonItemPhysics.body(item), IonItemPhysics.body(new Object()));
    }

    /** Whether some side of one of the two squares has the other wholly beyond it. */
    private static boolean apart(Pose one, Pose other) {
        for (float yaw : new float[]{one.yaw, other.yaw}) {
            for (int side = 0; side < 2; side++) {
                double axis = Math.toRadians(yaw + side * 90.0F);
                double distance = Math.abs((one.x - other.x) * Math.cos(axis) - (one.z - other.z) * Math.sin(axis));
                if (distance >= half(one, axis) + half(other, axis)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double half(Pose pose, double axis) {
        double turn = Math.toRadians(pose.yaw) - axis;
        return (Math.abs(Math.cos(turn)) + Math.abs(Math.sin(turn))) * BLOCK / 2.0;
    }

    private static Body resting(int id, boolean flat) {
        Body body = new Body();
        body.advance(0.0F, id, true, 0.0F, flat);
        return body;
    }

    private static Box plate() {
        return box(0.25F, 0.25F, PLATE / 2.0F);
    }

    private static Box block() {
        return box(BLOCK / 2.0F, BLOCK / 2.0F, BLOCK / 2.0F);
    }

    private static Box box(float x, float y, float z) {
        Box box = new Box();
        box.include(-x, -y, -z);
        box.include(x, y, z);
        return box;
    }
}
