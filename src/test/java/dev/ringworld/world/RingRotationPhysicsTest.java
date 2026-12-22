package dev.ringworld.world;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RingRotationPhysicsTest {
    private static final RingGeometry RING = new RingGeometry(128, 2_048);
    private static final double SURFACE_Y = RingGeometry.SURFACE_Y;
    private static final double OMEGA = RING.angularVelocity();
    private static final double R = RING.radius();
    private static final double CENTER = RING.physicalCenterY();

    @Test
    void gravityAlreadySuppliesSurfaceCentrifugal() {
        assertEquals(RingRotationPhysics.GRAVITY, OMEGA * OMEGA * R, 1.0e-9);
        Vec3 atRest = RingRotationPhysics.residualAcceleration(RING, SURFACE_Y, Vec3.ZERO);
        assertEquals(0.0, atRest.y, 1.0e-9);
        assertEquals(0.0, atRest.x, 1.0e-9);
    }

    @Test
    void spinwardMotionIsHeavierAndAntispinwardLighter() {
        Vec3 spinward = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y, new Vec3(4.0, 0.0, 0.0));
        Vec3 antispinward = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y, new Vec3(-4.0, 0.0, 0.0));
        assertEquals(RingRotationPhysics.GRAVITY - Math.pow(OMEGA * R + 4.0, 2.0) / R,
                spinward.y, 1.0e-9);
        assertEquals(RingRotationPhysics.GRAVITY - Math.pow(OMEGA * R - 4.0, 2.0) / R,
                antispinward.y, 1.0e-9);
        assertTrue(spinward.y < antispinward.y);
        assertEquals(0.0, spinward.x, 1.0e-9);
    }

    @Test
    void verticalCoriolisNeedsNoLeverArmInPhysicalVelocity() {
        Vec3 low = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y, new Vec3(0.0, 4.0, 0.0));
        Vec3 high = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y + 100.0, new Vec3(0.0, 4.0, 0.0));
        assertEquals(2.0 * OMEGA * 4.0, low.x, 1.0e-9);
        assertEquals(low.x, high.x, 1.0e-9);
    }

    @Test
    void risingWithTangentialSpeedCouplesThroughAngularMomentum() {
        double y = SURFACE_Y + 100.0;
        double r = RING.physicalRadiusAt(y);
        Vec3 acceleration = RingRotationPhysics.residualAcceleration(
                RING, y, new Vec3(3.0, 5.0, 0.0));
        assertEquals(2.0 * OMEGA * 5.0 + 3.0 * 5.0 / r, acceleration.x, 1.0e-9);
        assertEquals(RingRotationPhysics.GRAVITY - Math.pow(OMEGA * r + 3.0, 2.0) / r,
                acceleration.y, 1.0e-9);
    }

    @Test
    void apparentWeightFallsWithAltitude() {
        Vec3 high = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y + 100.0, Vec3.ZERO);
        assertEquals(OMEGA * OMEGA * 100.0, high.y, 1.0e-9);
    }

    @Test
    void chartBlocksPerMetreIsTheInverseRadiusRatio() {
        assertEquals(1.0, RingRotationPhysics.tangentialScale(RING, SURFACE_Y), 1.0e-12);
        double high = SURFACE_Y + 100.0;
        double r = RING.physicalRadiusAt(high);
        assertEquals(r / R, RingRotationPhysics.tangentialScale(RING, high), 1.0e-12);
        assertEquals(R / r, RingRotationPhysics.tangentialDisplacementFactor(RING, high), 1.0e-12);
        assertEquals(1.0, RingRotationPhysics.tangentialDisplacementFactor(RING, SURFACE_Y), 1.0e-12);
        assertEquals(1.0, RingRotationPhysics.tangentialDisplacementFactor(RING.netherTorus(), high), 1.0e-12);
        assertEquals(1.0, RingRotationPhysics.tangentialDisplacementFactor(RING, CENTER), 1.0e-12);
        assertEquals(1.0, RingRotationPhysics.tangentialDisplacementFactor(null, high), 1.0e-12);
    }

    @Test
    void toroidalGeometryHasNoResidualRotationForce() {
        RingGeometry torus = RING.netherTorus();
        assertEquals(Vec3.ZERO,
                RingRotationPhysics.residualAcceleration(torus, SURFACE_Y, new Vec3(4.0, 4.0, 4.0)));
        assertEquals(Vec3.ZERO,
                RingRotationPhysics.perTickDelta(torus, SURFACE_Y, new Vec3(0.2, 0.0, 0.0)));
    }

    @Test
    void centreHasNoTangentFrameAndIsLeftAlone() {
        assertEquals(Vec3.ZERO, RingRotationPhysics.residualAcceleration(
                RING, CENTER, new Vec3(4.0, 4.0, 0.0)));
        assertEquals(Vec3.ZERO, RingRotationPhysics.residualAcceleration(
                RING, CENTER + 10.0, new Vec3(4.0, 4.0, 0.0)));
    }

    @Test
    void perTickDeltaConvertsBlocksPerSecondToBlocksPerTick() {
        Vec3 motion = new Vec3(0.2158, 0.0, 0.0);
        Vec3 expected = RingRotationPhysics.residualAcceleration(
                RING, SURFACE_Y, motion.scale(20.0)).scale(1.0 / 400.0);
        Vec3 actual = RingRotationPhysics.perTickDelta(RING, SURFACE_Y, motion);
        assertEquals(expected.y, actual.y, 1.0e-12);
        assertEquals(-0.006905, actual.y, 1.0e-5);
    }

    @Test
    void matchesStraightCartesianMotion() {
        double[][] cases = {
                {0.0, SURFACE_Y, 4.317, 0.0},
                {0.0, SURFACE_Y, -4.317, 0.0},
                {0.0, SURFACE_Y, 0.0, -10.0},
                {0.0, SURFACE_Y + 100.0, 4.317, -12.0},
                {0.0, SURFACE_Y + 250.0, -30.0, 8.0},
        };
        for (double[] c : cases) {
            double x0 = c[0], y0 = c[1], tangential = c[2], vy = c[3];
            double r0 = RING.physicalRadiusAt(y0);
            double phi0 = x0 / R;
            double radialRate = -vy;
            double polarRate = tangential / r0 + OMEGA;
            double startY = r0 * Math.cos(phi0);
            double startZ = r0 * Math.sin(phi0);
            double velocityY = radialRate * Math.cos(phi0) - r0 * polarRate * Math.sin(phi0);
            double velocityZ = radialRate * Math.sin(phi0) + r0 * polarRate * Math.cos(phi0);
            double speedSquared = velocityY * velocityY + velocityZ * velocityZ;
            double radialRateNow = (startY * velocityY + startZ * velocityZ) / r0;
            double polarRateNow = (startY * velocityZ - startZ * velocityY) / (r0 * r0);
            double tangentialNow = r0 * (polarRateNow - OMEGA);
            double verticalAcceleration = -(speedSquared - radialRateNow * radialRateNow) / r0;
            double tangentialAcceleration = -radialRateNow * (polarRateNow + OMEGA);

            Vec3 residual = RingRotationPhysics.residualAcceleration(
                    RING, y0, new Vec3(tangentialNow, -radialRateNow, 0.0));
            assertEquals(tangentialNow, tangential, 1.0e-9);
            assertEquals(residual.x, tangentialAcceleration, 1.0e-6,
                    "tangential acceleration at " + tangential + "," + vy);
            assertEquals(residual.y - RingRotationPhysics.GRAVITY, verticalAcceleration, 1.0e-6,
                    "vertical acceleration at " + tangential + "," + vy);
        }
    }

    @Test
    void airDragRetentionScalesWithLocalPressure() {
        // Vanilla 0.91F at the 1 atm reference surface.
        assertEquals(RingRotationPhysics.AIR_DRAG_RETENTION,
                RingRotationPhysics.airDragRetention(RING, SURFACE_Y), 0.0);
        assertEquals(0.91, RingRotationPhysics.AIR_DRAG_RETENTION, 0.0);
        assertEquals(RingRotationPhysics.AIR_DRAG_RETENTION,
                RingRotationPhysics.airDragRetention(RING, SURFACE_Y - 200.0), 0.0);

        // Higher up, the drag deficit shrinks in proportion to the local pressure.
        double p320 = RING.atmospherePressureAtY(320.0);
        assertEquals(1.0 - 0.09 * p320, RingRotationPhysics.airDragRetention(RING, 320.0), 1.0e-12);
        double pAxis = RING.atmospherePressureAtAxis();
        assertEquals(1.0 - 0.09 * pAxis,
                RingRotationPhysics.airDragRetention(RING, RING.physicalCenterY()), 1.0e-12);

        // Monotone: retention only ever rises with altitude towards no drag at all.
        double previous = 0.0;
        for (double y = SURFACE_Y; y <= RING.physicalCenterY(); y += 16.0) {
            double retention = RingRotationPhysics.airDragRetention(RING, y);
            assertTrue(retention >= previous, "drag retention fell at Y=" + y);
            assertTrue(retention >= RingRotationPhysics.AIR_DRAG_RETENTION && retention <= 1.0);
            previous = retention;
        }

        // A steeper falloff is thinner air: less drag at the same altitude.
        RingGeometry steep = RING.withAtmosphereFalloff(0.01);
        assertTrue(RingRotationPhysics.airDragRetention(steep, 320.0)
                > RingRotationPhysics.airDragRetention(RING, 320.0));
        // Uniform air keeps vanilla drag at every altitude.
        RingGeometry uniform = RING.withAtmosphereFalloff(0.0);
        for (double y : new double[] {SURFACE_Y, 320.0, RING.physicalCenterY()}) {
            assertEquals(RingRotationPhysics.AIR_DRAG_RETENTION,
                    RingRotationPhysics.airDragRetention(uniform, y), 1.0e-12);
        }
        // Toroidal geometry and missing geometry are not a spinning ring.
        assertEquals(RingRotationPhysics.AIR_DRAG_RETENTION,
                RingRotationPhysics.airDragRetention(RING.netherTorus(), 320.0), 0.0);
        assertEquals(RingRotationPhysics.AIR_DRAG_RETENTION,
                RingRotationPhysics.airDragRetention(null, 320.0), 0.0);
    }
}
