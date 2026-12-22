package dev.ringworld.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RingInertialLookTest {
    private static final RingGeometry MEDIUM = new RingGeometry(128, 16_384);
    private static final double SURFACE = RingGeometry.SURFACE_Y;

    @Test
    void surfaceIsFullyChartAnchored() {
        // 1 atm and full gravity on the reference surface.
        assertEquals(1.0, RingInertialLook.surfaceAnchoring(MEDIUM, SURFACE), 0.0);
        assertEquals(1.0, RingInertialLook.surfaceAnchoring(MEDIUM, SURFACE - 40.0), 0.0);
    }

    @Test
    void axisIsFullyCartesianAnchored() {
        // Effective gravity omega^2 r vanishes at the spin axis, so the lower of
        // the two percents drives the blend to zero even where air remains.
        assertEquals(0.0, RingInertialLook.surfaceAnchoring(
                MEDIUM, MEDIUM.physicalCenterY()), 1.0e-12);
        assertEquals(1.0 / MEDIUM.radius(), RingInertialLook.surfaceAnchoring(
                MEDIUM, MEDIUM.physicalCenterY() - 1.0), 1.0e-12);
    }

    @Test
    void lowerOfAirPressureAndGravityGoverns() {
        RingGeometry thickAir = new RingGeometry(128, 16_384, false, 0.0);
        double y = SURFACE + 256.0;
        double gravity = MEDIUM.physicalRadiusAt(y) / MEDIUM.radius();
        double pressure = Math.exp(-0.001 * 256.0);
        assertTrue(pressure < gravity);
        assertEquals(pressure, RingInertialLook.surfaceAnchoring(MEDIUM, y), 1.0e-12);
        // Uniform air: pressure stays at 1 atm, so gravity alone sets the blend.
        assertEquals(gravity, RingInertialLook.surfaceAnchoring(thickAir, y), 1.0e-12);
        // Vacuum: pressure dominates everywhere above the surface.
        RingGeometry vacuum = new RingGeometry(128, 16_384, false, 0.05);
        assertEquals(Math.exp(-0.05 * 256.0),
                RingInertialLook.surfaceAnchoring(vacuum, y), 1.0e-12);
    }

    @Test
    void blendIsMonotonicAndAlwaysWithinUnitRange() {
        RingGeometry vacuum = new RingGeometry(128, 2_048, false, 0.05);
        double previous = 1.0;
        for (double y = SURFACE; y <= vacuum.physicalCenterY() + 64.0; y += 16.0) {
            double blend = RingInertialLook.surfaceAnchoring(vacuum, y);
            assertTrue(blend >= 0.0 && blend <= 1.0, "blend out of range at y=" + y);
            assertTrue(blend <= previous + 1.0e-12, "blend rose with altitude at y=" + y);
            previous = blend;
        }
        assertEquals(0.0, previous, 1.0e-12);
    }

    @Test
    void flatGeometryKeepsTheChartLook() {
        assertEquals(1.0, RingInertialLook.surfaceAnchoring(null, SURFACE), 0.0);
        RingGeometry torus = MEDIUM.netherTorus();
        assertEquals(1.0, RingInertialLook.surfaceAnchoring(torus, SURFACE + 1_000.0), 0.0);
    }

    @Test
    void unitAnchoringLeavesTheLookVectorUntouched() {
        double[] look = {0.6, 0.8, 0.0};
        double[] out = RingInertialLook.anchoredLook(look[0], look[1], look[2], 1.2345, 1.0);
        assertEquals(look[0], out[0], 0.0);
        assertEquals(look[1], out[1], 0.0);
        assertEquals(look[2], out[2], 0.0);
    }

    @Test
    void zeroAnchoringRotatesTheLookVectorAboutTheRingAxis() {
        double[] look = {0.6, 0.8, 0.0};
        double angle = -0.75;
        double[] out = RingInertialLook.anchoredLook(look[0], look[1], look[2], angle, 0.0);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        assertEquals(look[0] * cos - look[1] * sin, out[0], 1.0e-12);
        assertEquals(look[0] * sin + look[1] * cos, out[1], 1.0e-12);
        assertEquals(look[2], out[2], 0.0);
        // A rotation never changes the length nor the along-axis component.
        assertEquals(Math.hypot(look[0], look[1]), Math.hypot(out[0], out[1]), 1.0e-12);
    }

    @Test
    void blendIsLinearInTheAngle() {
        double[] full = RingInertialLook.anchoredLook(1.0, 0.0, 0.0, 0.8, 0.0);
        double[] half = RingInertialLook.anchoredLook(1.0, 0.0, 0.0, 0.8, 0.5);
        double[] quarter = RingInertialLook.anchoredLook(1.0, 0.0, 0.0, 0.8, 0.75);
        assertEquals(Math.cos(0.8), full[0], 1.0e-12);
        assertEquals(Math.sin(0.8), full[1], 1.0e-12);
        assertEquals(Math.cos(0.4), half[0], 1.0e-12);
        assertEquals(Math.sin(0.4), half[1], 1.0e-12);
        assertEquals(Math.cos(0.2), quarter[0], 1.0e-12);
        assertEquals(Math.sin(0.2), quarter[1], 1.0e-12);
    }

    @Test
    void yawPitchInvertsMinecraftLookVector() {
        double[][] samples = {
                {0.0, 0.0}, {90.0, 0.0}, {180.0, 0.0}, {-135.0, 30.0},
                {37.5, -62.25}, {210.0, 89.0}, {-10.0, -89.0},
        };
        for (double[] sample : samples) {
            double[] look = viewVector(sample[1], sample[0]);
            float[] yawPitch = RingInertialLook.yawPitch(look[0], look[1], look[2], 0.0F);
            assertEquals(sample[1], yawPitch[1], 1.0e-4);
            assertEquals(0.0, shortestDelta(sample[0], yawPitch[0]), 1.0e-4);
            double[] roundTrip = viewVector(yawPitch[1], yawPitch[0]);
            for (int i = 0; i < 3; i++) assertEquals(look[i], roundTrip[i], 1.0e-9);
        }
    }

    @Test
    void anchoredLookStillReconstructsAsYawPitch() {
        // A look vector rotated about the ring axis and rebuilt with zero roll
        // must reproduce the rotated direction exactly: that is what keeps the
        // camera's up vector on the local vertical.
        double angle = 1.1;
        for (double yaw = -180.0; yaw <= 180.0; yaw += 45.0) {
            for (double pitch = -80.0; pitch <= 80.0; pitch += 40.0) {
                double[] look = viewVector(pitch, yaw);
                double[] rotated = RingInertialLook.anchoredLook(
                        look[0], look[1], look[2], angle, 0.0);
                float[] yawPitch = RingInertialLook.yawPitch(
                        rotated[0], rotated[1], rotated[2], (float)yaw);
                double[] rebuilt = viewVector(yawPitch[1], yawPitch[0]);
                for (int i = 0; i < 3; i++) {
                    assertEquals(rotated[i], rebuilt[i], 1.0e-6,
                            "yaw=" + yaw + " pitch=" + pitch + " axis " + i);
                }
            }
        }
    }

    @Test
    void yawStaysContinuousWithTheEntityYaw() {
        // The nearest equivalent angle is returned, so the camera's reported yaw
        // never jumps a whole turn away from the entity's unwrapped yaw.
        double[] look = viewVector(0.0, 10.0);
        float[] wrapped = RingInertialLook.yawPitch(look[0], look[1], look[2], 0.0F);
        assertEquals(10.0, wrapped[0], 1.0e-4);
        float[] unwrapped = RingInertialLook.yawPitch(look[0], look[1], look[2], 730.0F);
        assertEquals(730.0, unwrapped[0], 1.0e-4);
        float[] negative = RingInertialLook.yawPitch(look[0], look[1], look[2], -350.0F);
        assertEquals(-350.0, negative[0], 1.0e-4);
    }

    @Test
    void poleKeepsThePreviousYaw() {
        float[] up = RingInertialLook.yawPitch(0.0, 1.0, 0.0, 123.0F);
        assertEquals(123.0F, up[0], 0.0F);
        assertEquals(-90.0F, up[1], 0.0F);
        float[] down = RingInertialLook.yawPitch(0.0, -1.0, 0.0, -77.0F);
        assertEquals(-77.0F, down[0], 0.0F);
        assertEquals(90.0F, down[1], 0.0F);
    }

    @Test
    void skyRotationMatchesAnchoredLookAtZeroBlend() {
        // With no surface anchoring the camera must apply exactly the sky's own
        // rotation, so a star fixed in Cartesian space stays put in the view.
        RingGeometry ring = new RingGeometry(128, 2_048);
        float skyAngle = RingSkyCycle.starFieldAngleRadians(ring, 333.0, 9_000L, 0.5F);
        double[] look = viewVector(-20.0, 65.0);
        double[] anchored = RingInertialLook.anchoredLook(
                look[0], look[1], look[2], skyAngle, 0.0);
        double[] expected = RingInertialLook.anchoredLook(
                look[0], look[1], look[2], skyAngle, 1.0);
        // Sanity: with full anchoring the vector is unchanged.
        for (int i = 0; i < 3; i++) assertEquals(look[i], expected[i], 0.0);
        // And the anchored vector is the chart-frame image of the same inertial
        // direction: rotating it back by the sky angle returns the original.
        double[] back = RingInertialLook.anchoredLook(
                anchored[0], anchored[1], anchored[2], -skyAngle, 0.0);
        for (int i = 0; i < 3; i++) assertEquals(look[i], back[i], 1.0e-12);
    }

    @Test
    void anchoringStrengthIsZeroAtTheSurfaceAndRampsLinearlyInside() {
        // Surface (1 atm, full gravity): chart-fixed, no motion at all.
        assertEquals(0.0, RingInertialLook.anchoringStrength(MEDIUM, SURFACE, false), 0.0);
        assertEquals(0.0, RingInertialLook.anchoringStrength(MEDIUM, SURFACE - 40.0, false), 0.0);
        // Medium ring: pressure (falloff 0.001) is the lower fraction, so
        // f = exp(-0.001 h) sets the raw anchoring amount below the surface.
        double atTwoThirds = SURFACE + Math.log(1.5) / 0.001;
        assertEquals(2.0 / 3.0, RingInertialLook.surfaceAnchoring(MEDIUM, atTwoThirds), 1.0e-9);
        // The lowest third of the raw anchoring range is a dead zone.
        assertEquals(0.0, RingInertialLook.anchoringStrength(MEDIUM, atTwoThirds, false), 1.0e-9);
        // Above it: strength = 1 - 1.5 f, clamped.
        assertEquals(0.25, RingInertialLook.anchoringStrength(
                MEDIUM, SURFACE + Math.log(2.0) / 0.001, false), 1.0e-9);
        assertEquals(0.5, RingInertialLook.anchoringStrength(
                MEDIUM, SURFACE + Math.log(3.0) / 0.001, false), 1.0e-9);
        assertEquals(0.7, RingInertialLook.anchoringStrength(
                MEDIUM, SURFACE + Math.log(5.0) / 0.001, false), 1.0e-9);
        // The spin axis: fully Cartesian.
        assertEquals(1.0, RingInertialLook.anchoringStrength(
                MEDIUM, MEDIUM.physicalCenterY(), false), 1.0e-12);
    }

    @Test
    void standingOnTheGroundNeverMovesTheLook() {
        double high = SURFACE + Math.log(5.0) / 0.001;
        assertTrue(RingInertialLook.anchoringStrength(MEDIUM, high, false) > 0.0);
        assertEquals(0.0, RingInertialLook.anchoringStrength(MEDIUM, high, true), 0.0);
        assertEquals(0.0, RingInertialLook.anchoringStrength(
                MEDIUM, MEDIUM.physicalCenterY(), true), 0.0);
    }

    @Test
    void flatGeometryNeverAnchors() {
        assertEquals(0.0, RingInertialLook.anchoringStrength(null, SURFACE + 2_000.0, false), 0.0);
        assertEquals(0.0, RingInertialLook.anchoringStrength(
                MEDIUM.netherTorus(), SURFACE + 2_000.0, false), 0.0);
    }

    @Test
    void lookStepScalesOnlyTheSkysOwnRotation() {
        assertEquals(0.0, RingInertialLook.lookStep(0.01, 0.0), 0.0);
        assertEquals(0.01, RingInertialLook.lookStep(0.01, 1.0), 0.0);
        assertEquals(0.0025, RingInertialLook.lookStep(0.01, 0.25), 1.0e-15);
        assertEquals(-0.0025, RingInertialLook.lookStep(-0.01, 0.25), 1.0e-15);
        // The strength is clamped, so the look can never outrun the sky.
        assertEquals(0.01, RingInertialLook.lookStep(0.01, 4.0), 0.0);
        assertEquals(0.0, RingInertialLook.lookStep(0.01, -1.0), 0.0);
    }

    @Test
    void lookNeverOutrunsTheSkyWhileClimbingThroughTheBlend() {
        // The old absolute blend turned the look by a*(1-s), so climbing (which
        // changes s) injected a step proportional to the elapsed, ever-growing
        // angle a — the view outran the stars. A rate blend can only ever take
        // a fraction of each frame's sky step.
        RingGeometry ring = MEDIUM;
        double omega = ring.angularVelocity();
        double frameSeconds = 0.05;
        double skyStep = -omega * frameSeconds;
        double accumulated = 0.0;
        for (int frame = 1; frame <= 200; frame++) {
            double y = SURFACE + frame * 10.0;
            double strength = RingInertialLook.anchoringStrength(ring, y, false);
            double step = RingInertialLook.lookStep(skyStep, strength);
            assertTrue(Math.abs(step) <= Math.abs(skyStep) + 1.0e-15,
                    "step " + step + " outran the sky's " + skyStep + " at frame " + frame);
            accumulated = accumulated + step;
        }
        assertTrue(Math.abs(accumulated) <= Math.abs(skyStep * 200) + 1.0e-12);
    }

    @Test
    void anchoredStepStaysSmallAcrossTheStarFieldWrap() {
        // Following the unwrapped sky angle means the look never takes a
        // whole-turn step when the wrapped sky angle rolls over.
        RingGeometry ring = new RingGeometry(128, 2_048);
        double periodTicks = ring.period() * RingSkyCycle.TICKS_PER_SECOND;
        double before = RingSkyCycle.starFieldAngleUnwrappedRadians(ring, 1.0, periodTicks - 1.0);
        double after = RingSkyCycle.starFieldAngleUnwrappedRadians(ring, 1.0, periodTicks + 1.0);
        double step = RingInertialLook.lookStep(after - before, 1.0);
        assertEquals(-ring.angularVelocity() * 0.1, step, 1.0e-9);
        assertTrue(Math.abs(step) < 0.1, "step " + step);
    }

    @Test
    void lookVectorMatchesTheEntityViewVectorFormula() {
        for (double yaw = -180.0; yaw <= 180.0; yaw += 30.0) {
            for (double pitch = -75.0; pitch <= 75.0; pitch += 25.0) {
                double[] mine = RingInertialLook.lookVector((float)yaw, (float)pitch);
                double[] reference = viewVector(pitch, yaw);
                for (int i = 0; i < 3; i++) assertEquals(reference[i], mine[i], 1.0e-12,
                        "yaw=" + yaw + " pitch=" + pitch + " axis " + i);
            }
        }
    }

    @Test
    void rotateAnglesTurnsTheLookDirectionAboutTheRingAxis() {
        float yaw = 35.0F;
        float pitch = -22.0F;
        double delta = 0.4;
        float[] out = RingInertialLook.rotateAngles(yaw, pitch, delta);
        double[] before = viewVector(pitch, yaw);
        double[] expected = RingInertialLook.anchoredLook(before[0], before[1], before[2], delta, 0.0);
        double[] actual = viewVector(out[1], out[0]);
        for (int i = 0; i < 3; i++) assertEquals(expected[i], actual[i], 1.0e-6);
    }

    @Test
    void zeroStepLeavesAnUnwrappedYawAlone() {
        float[] same = RingInertialLook.rotateAngles(730.0F, 10.0F, 0.0);
        assertEquals(730.0F, same[0], 1.0e-3);
        assertEquals(10.0F, same[1], 1.0e-3);
    }

    @Test
    void smallStepsAccumulateToTheWholeRotation() {
        // What the per-frame accumulation does: N tiny steps of the anchoring
        // angle must land where one rotation by the total would.
        float yaw = -40.0F;
        float pitch = 15.0F;
        double total = 1.1;
        int steps = 110;
        for (int step = 0; step < steps; step++) {
            float[] next = RingInertialLook.rotateAngles(yaw, pitch, total / steps);
            yaw = next[0];
            pitch = next[1];
        }
        double[] start = viewVector(15.0, -40.0);
        double[] expected = RingInertialLook.anchoredLook(start[0], start[1], start[2], total, 0.0);
        double[] actual = viewVector(pitch, yaw);
        for (int i = 0; i < 3; i++) assertEquals(expected[i], actual[i], 1.0e-6);
    }

    /** Entity.calculateViewVector(pitch, yaw) in the mapped 1.21.1 jar. */
    private static double[] viewVector(double pitch, double yaw) {
        double pitchRad = Math.toRadians(pitch);
        double yawRad = Math.toRadians(yaw);
        return new double[]{
                -Math.sin(yawRad) * Math.cos(pitchRad),
                -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad)
        };
    }

    private static double shortestDelta(double from, double to) {
        double delta = (to - from) % 360.0;
        if (delta > 180.0) delta -= 360.0;
        if (delta < -180.0) delta += 360.0;
        return delta;
    }
}
