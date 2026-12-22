package dev.ringworld.world;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RingAxisCrossingTest {
    private static final RingGeometry RING = new RingGeometry(128, 2_048);
    private static final double R = RING.radius();
    private static final double CENTER = RING.physicalCenterY();
    private static final double C = RING.circumferenceBlocks();
    private static final double HALF = C * 0.5;

    @Test
    void pastAxisIsTheCentreAndBeyond() {
        assertFalse(RingAxisCrossing.pastAxis(RING, CENTER - 1.0));
        assertTrue(RingAxisCrossing.pastAxis(RING, CENTER));
        assertTrue(RingAxisCrossing.pastAxis(RING, CENTER + 10.0));
    }

    @Test
    void foldKeepsThePhysicalPoint() {
        double x = 300.25;
        double y = CENTER + 5.0;
        double z = 12.0;
        Vec3 folded = RingAxisCrossing.foldedPosition(RING, x, y, z);
        double signedRadius = RING.physicalRadiusAt(y);
        assertTrue(signedRadius < 0.0);
        double[] before = embed(signedRadius, x / R, z);
        double[] after = embed(RING.physicalRadiusAt(folded.y), folded.x / R, folded.z);
        assertEquals(before[0], after[0], 1.0e-9);
        assertEquals(before[1], after[1], 1.0e-9);
        assertEquals(before[2], after[2], 1.0e-9);
        assertTrue(RING.physicalRadiusAt(folded.y) > 0.0);
        assertEquals(z, folded.z, 0.0);
        assertEquals(RING.wrapX(x + HALF), folded.x, 1.0e-9);
    }

    @Test
    void foldKeepsThePhysicalVelocity() {
        double x = 700.0;
        double y = CENTER + 40.0;
        for (double[] state : new double[][]{{0.0, 11.0, 0.0}, {2.5, -7.0, 1.5}, {-4.0, 3.0, -2.0}}) {
            Vec3 velocity = new Vec3(state[0], state[1], state[2]);
            Vec3 folded = RingAxisCrossing.foldedPosition(RING, x, y, 3.0);
            double[] before = physicalVelocity(x, y, velocity.x, velocity.y, velocity.z);
            double[] after = physicalVelocity(folded.x, folded.y,
                    RingAxisCrossing.foldedVelocity(velocity).x,
                    RingAxisCrossing.foldedVelocity(velocity).y,
                    RingAxisCrossing.foldedVelocity(velocity).z);
            assertArrayEquals(before, after, 1.0e-9);
            if (state[0] != 0.0) {
                // Negating the tangential component as well would not be the same motion.
                double[] flipped = physicalVelocity(folded.x, folded.y, -state[0], -state[1], state[2]);
                assertNotEquals(before[1], flipped[1], 1.0e-6);
            }
        }
    }

    @Test
    void foldedPitchKeepsThePhysicalLookDirection() {
        double x = 700.0;
        double y = CENTER + 20.0;
        Vec3 folded = RingAxisCrossing.foldedPosition(RING, x, y, 0.0);
        for (float pitch : new float[]{-90.0f, -37.5f, 0.0f, 12.0f, 90.0f}) {
            for (float yaw : new float[]{-180.0f, -25.0f, 0.0f, 61.0f, 179.0f}) {
                double[] look = lookDirection(yaw, pitch);
                double[] before = physicalVelocity(x, y, look[0], look[1], look[2]);
                double[] turned = lookDirection(yaw, RingAxisCrossing.foldedPitch(pitch));
                double[] after = physicalVelocity(folded.x, folded.y, turned[0], turned[1], turned[2]);
                assertArrayEquals(before, after, 1.0e-9);
            }
        }
    }

    @Test
    void foldIsAnInvolutionAndKeepsAngularMomentum() {
        double x = 700.0;
        double y = CENTER + 40.0;
        Vec3 once = RingAxisCrossing.foldedPosition(RING, x, y, 3.0);
        Vec3 twice = RingAxisCrossing.foldedPosition(RING, once.x, once.y, once.z);
        assertEquals(RING.wrapX(x), twice.x, 1.0e-9);
        assertEquals(y, twice.y, 1.0e-9);
        assertEquals(3.0, twice.z, 1.0e-9);
        assertEquals(-RING.physicalRadiusAt(y), RING.physicalRadiusAt(once.y), 1.0e-9);

        Vec3 velocity = RingAxisCrossing.foldedVelocity(new Vec3(2.5, -7.0, 1.5));
        assertEquals(2.5, velocity.x, 0.0);
        assertEquals(7.0, velocity.y, 0.0);
        assertEquals(1.5, velocity.z, 0.0);
    }

    @Test
    void eyePivotFoldsTheEyeExactly() {
        double eyeHeight = 1.62;
        double eye = CENTER + 0.25;
        double feet = eye - eyeHeight;
        Vec3 pivotFolded = RingAxisCrossing.foldedPosition(RING, 700.0, feet, 0.0, CENTER - eyeHeight);
        assertEquals(2.0 * CENTER - eye, pivotFolded.y + eyeHeight, 1.0e-9);
        assertEquals(CENTER - 0.25, pivotFolded.y + eyeHeight, 1.0e-9);
    }

    private static double[] lookDirection(double yaw, double pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        return new double[]{
                -Math.sin(yawRadians) * Math.cos(pitchRadians),
                -Math.sin(pitchRadians),
                Math.cos(yawRadians) * Math.cos(pitchRadians)};
    }

    /** Chart tangent vector at (x, y) pushed into the physical embedding. */
    private static double[] physicalVelocity(double x, double y, double vx, double vy, double vz) {
        double signedRadius = RING.physicalRadiusAt(y);
        double sign = Math.signum(signedRadius);
        double theta = 2.0 * Math.PI * x / C;
        return new double[]{
                vz,
                -sign * vx * Math.sin(theta) - vy * Math.cos(theta),
                sign * vx * Math.cos(theta) - vy * Math.sin(theta)};
    }

    private static double[] embed(double radius, double theta, double z) {
        return new double[]{z, radius * Math.cos(theta), radius * Math.sin(theta)};
    }
}
