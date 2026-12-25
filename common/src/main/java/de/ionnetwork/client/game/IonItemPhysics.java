package de.ionnetwork.client.game;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Item Physics: dropped items tumble as they fall and come to rest on the ground, a stack as a pile
 * and items that share a spot on top of each other. Only the drawing changes: where an item is and
 * who may pick it up stay the server's business.
 *
 * <p>Used from the render thread only. Pure Java 8, no Minecraft imports.
 */
public final class IonItemPhysics {

    /** How close two items lie, on each axis, to be drawn on top of each other. */
    public static final float REACH = 0.2F;
    /** Items are not raised further than this above where they really are. */
    private static final float MAX_LIFT = 0.75F;
    /** Degrees a tick at full speed. */
    private static final float SPIN = 18.0F;
    private static final float FULL_SPEED = 0.3F;
    /** Slower than this an item in the air is held there (a cobweb) and settles. */
    private static final float STILL = 0.02F;
    /** Keeps the faces of two layers from flickering through each other. */
    private static final float GAP = 0.002F;

    /** The mod this feature is modelled on, in its packages for both game versions. */
    private static final String[] ORIGINAL = {
            "com/creativemd/itemphysic/ItemPhysic.class",
            "com/creativemd/itemphysiclite/ItemPhysicLite.class",
            "team/creative/itemphysic/ItemPhysic.class",
            "team/creative/itemphysiclite/ItemPhysicLite.class"};

    private static final Map<Object, Body> BODIES = new WeakHashMap<>();
    private static Boolean originalInstalled;

    private IonItemPhysics() {
    }

    /** Whether items are to be drawn this way; never next to the ItemPhysic mod, which does it itself. */
    public static boolean active() {
        if (!IonVisuals.itemPhysics()) {
            return false;
        }
        if (originalInstalled == null) {
            boolean found = false;
            for (String name : ORIGINAL) {
                found |= IonItemPhysics.class.getClassLoader().getResource(name) != null;
            }
            originalInstalled = found;
        }
        return !originalInstalled;
    }

    /** What is remembered of a dropped item between frames. */
    public static Body body(Object entity) {
        Body body = BODIES.get(entity);
        if (body == null) {
            body = new Body();
            BODIES.put(entity, body);
        }
        return body;
    }

    /** The space a model takes up, as it is drawn on the ground, in blocks. */
    public static final class Box {
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float minZ = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;
        private float maxZ = -Float.MAX_VALUE;

        public void include(float x, float y, float z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }

        public boolean isEmpty() {
            return minX > maxX;
        }

        public float centerX() {
            return (minX + maxX) / 2.0F;
        }

        public float centerY() {
            return (minY + maxY) / 2.0F;
        }

        public float centerZ() {
            return (minZ + maxZ) / 2.0F;
        }

        float width() {
            return Math.max(maxX - minX, maxZ - minZ);
        }

        /** How far the model reaches above and below its centre when tipped over by {@code tilt} degrees. */
        float reach(float tilt) {
            double angle = Math.toRadians(tilt);
            return (float) (Math.abs(Math.cos(angle)) * (maxY - minY) + Math.abs(Math.sin(angle)) * (maxZ - minZ)) / 2.0F;
        }
    }

    /**
     * Where one copy of the item is drawn. In this order: move by x, y and z, turn by {@code yaw}
     * around the vertical, tip by {@code tilt} around the x axis, move the box's centre to the origin.
     */
    public static final class Pose {
        public final float x;
        public final float y;
        public final float z;
        public final float yaw;
        public final float tilt;

        Pose(float x, float y, float z, float yaw, float tilt) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.tilt = tilt;
        }
    }

    public static final class Body {
        private boolean seen;
        private float time;
        private float angle;
        private float lift;
        private float liftTarget;
        private float height;
        private float nextLook;
        private boolean resting;

        /**
         * Moves on to {@code now}, in ticks.
         *
         * @param supported whether the item lies on the ground or floats in water
         * @param speed     in blocks a tick
         * @param flat      whether it is a plate, which may land on either side
         */
        public void advance(float now, int id, boolean supported, float speed, boolean flat) {
            float passed = now - time;
            boolean fresh = !seen || passed < -1.0F || passed > 40.0F;
            time = now;
            resting = supported || speed < STILL;
            if (fresh) {
                seen = true;
                angle = resting ? 0.0F : hash(id, 7) * 360.0F;
                lift = 0.0F;
                liftTarget = 0.0F;
                nextLook = now;
                return;
            }
            passed = Math.max(0.0F, passed);
            float ease = 1.0F - (float) Math.exp(-0.5F * passed);
            if (resting) {
                float side = flat ? 180.0F : 360.0F;
                angle += (Math.round(angle / side) * side - angle) * ease;
            } else {
                angle = (angle + SPIN * Math.min(1.0F, speed / FULL_SPEED) * passed) % 360.0F;
                liftTarget = 0.0F;
                nextLook = now;
            }
            lift += (liftTarget - lift) * ease;
        }

        /** Whether it is time to look for the items below this one again, which is not done every frame. */
        public boolean looksBelow() {
            if (!resting || time < nextLook) {
                return false;
            }
            nextLook = time + 10.0F;
            return true;
        }

        /** The top of the pile, above the ground. */
        public float top() {
            return resting ? liftTarget + height : 0.0F;
        }

        /** Lies on top of what reaches up to {@code top}. */
        public void restOn(float top) {
            liftTarget = Math.min(MAX_LIFT, top);
        }

        /** Copy {@code index} of the {@code count} that are drawn for the stack. */
        public Pose pose(Box box, int id, boolean flat, int count, int index) {
            float lying = flat ? -90.0F : 0.0F;
            float thickness = 2.0F * box.reach(lying) + GAP;
            height = thickness * (layer(flat, count, count - 1) + 1);
            float tilt = lying + angle;
            float turn = hash(id, 0) * 360.0F;
            float x = 0.0F;
            float z = 0.0F;
            float yaw = turn;
            if (index > 0 && flat) {
                x = (hash(id, index * 3) - 0.5F) * 0.3F * box.width();
                z = (hash(id, index * 3 + 1) - 0.5F) * 0.3F * box.width();
                yaw += (hash(id, index * 3 + 2) - 0.5F) * 70.0F;
            } else if (!flat) {
                int below = count < 3 ? 1 : count - 1;
                if (below > 1 && index < below) {
                    // Side by side in a square around the middle, just far enough apart not to touch.
                    float apart = box.width() * 0.55F;
                    float right = (index & 1) == 0 ? -apart : apart;
                    float front = below == 2 ? 0.0F : index < 2 ? -apart : apart;
                    double around = Math.toRadians(turn);
                    x = (float) (right * Math.cos(around) + front * Math.sin(around));
                    z = (float) (front * Math.cos(around) - right * Math.sin(around));
                } else if (index > 0) {
                    yaw += 20.0F + hash(id, index) * 50.0F;
                }
            }
            float y = lift + box.reach(tilt) + GAP + thickness * layer(flat, count, index);
            return new Pose(x, y, z, yaw, tilt);
        }

        /** Plates lie one on the other; of three blocks and more the last lies on top of the rest. */
        private static int layer(boolean flat, int count, int index) {
            if (flat || count < 3) {
                return index;
            }
            return index == count - 1 ? 1 : 0;
        }
    }

    /** A number from 0 to 1 that stays the same for the item. */
    private static float hash(int id, int salt) {
        int h = id * 0x9E3779B9 + salt * 0x85EBCA6B;
        h = (h ^ (h >>> 15)) * 0xC2B2AE35;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65536.0F;
    }
}
