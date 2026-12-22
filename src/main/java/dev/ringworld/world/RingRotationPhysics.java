package dev.ringworld.world;

import net.minecraft.world.phys.Vec3;

/**
 * Rotating-frame (fictitious) acceleration for the canonical chart.
 *
 * <p>Canonical coordinates are a cylindrical grid: +X is the spinward angle
 * ({@code theta = x / R}, so one x block is {@code s = r / R} metres), +Y is
 * local up towards the ring centre and +Z is the rotation axis along which
 * omega points. Because x is an angle, horizontal velocity is taken as the
 * physical tangential speed {@code v_theta = r * theta'} and the chart advances
 * x by {@code dtheta * R = v_theta * R / r} blocks per second; see
 * {@link #tangentialDisplacementFactor(RingGeometry, double)}.</p>
 *
 * <p>In those variables the exact accelerations of free Cartesian motion are
 * the textbook rotating-frame terms plus the two polar-coupling terms:</p>
 *
 * <pre>
 * dv_theta/dt = 2 omega v_y + v_theta v_y / r
 * dy/dt       = -(omega r + v_theta)^2 / r
 * </pre>
 *
 * <p>Vanilla gravity already applies {@link #GRAVITY} along -Y, which equals
 * {@code omega^2 * R} at the reference surface, so this class returns the
 * acceleration that is still missing on top of it. Toroidal (marked Nether)
 * geometry is not a spinning cylinder and gets no force, and the degenerate
 * ring centre (r &lt;= 0) has no tangent frame and is handled by
 * {@link RingAxisCrossing}.</p>
 */
public final class RingRotationPhysics {
    /** Vanilla gameplay gravity in blocks/s^2 (0.08 blocks/tick^2). */
    public static final double GRAVITY = 32.0;
    public static final int TICKS_PER_SECOND = 20;

    private RingRotationPhysics() { }

    /** Physical metres per x block at height {@code y}: {@code r / R}. */
    public static double tangentialScale(RingGeometry geometry, double y) {
        return geometry.physicalRadiusAt(y) / geometry.radius();
    }

    /**
     * Chart x blocks traversed per physical metre: {@code R / r}. Returns 1
     * where the chart is Euclidean (toroidal geometry, the ring centre).
     */
    public static double tangentialDisplacementFactor(RingGeometry geometry, double y) {
        if (geometry == null || geometry.toroidal()) return 1.0;
        double radius = geometry.physicalRadiusAt(y);
        if (radius <= 0.0) return 1.0;
        return geometry.radius() / radius;
    }

    /** Vanilla per-tick horizontal air-drag retention at full surface pressure. */
    public static final double AIR_DRAG_RETENTION = 0.91;

    /**
     * Horizontal air-drag retention for one tick at an intrinsic {@code y}:
     * vanilla's 0.91 at the reference surface, easing towards 1.0 (no drag) as
     * the local air pressure falls. Linear in {@link RingGeometry} pressure,
     * so vacuum carries no air drag and toroidal geometry keeps vanilla drag.
     */
    public static double airDragRetention(RingGeometry geometry, double y) {
        if (geometry == null || geometry.toroidal()) return AIR_DRAG_RETENTION;
        double pressure = geometry.atmospherePressureAtY(y);
        return 1.0 - (1.0 - AIR_DRAG_RETENTION) * pressure;
    }

    /**
     * Residual acceleration in blocks/s^2 for {@code velocity} in blocks/s,
     * where {@code velocity.x} is the physical tangential speed.
     */
    public static Vec3 residualAcceleration(RingGeometry geometry, double y, Vec3 velocity) {
        if (geometry == null || geometry.toroidal()) return Vec3.ZERO;
        double radius = geometry.physicalRadiusAt(y);
        if (radius <= 0.0) return Vec3.ZERO;
        double omega = geometry.angularVelocity();
        double tangential = velocity.x;
        // Coriolis 2 omega v_y plus the polar-coupling term v_theta v_y / r.
        double spinward = 2.0 * omega * velocity.y + tangential * velocity.y / radius;
        // Centrifugal omega^2 r, Coriolis 2 omega v_theta and centripetal
        // v_theta^2 / r, less the gravity vanilla already applies.
        double vertical = GRAVITY - Math.pow(omega * radius + tangential, 2.0) / radius;
        return new Vec3(spinward, vertical, 0.0);
    }

    /**
     * Per-tick change in {@code deltaMovement} (blocks/tick) for a current
     * {@code deltaMovement} also in blocks/tick.
     */
    public static Vec3 perTickDelta(RingGeometry geometry, double y, Vec3 motion) {
        double ticks = TICKS_PER_SECOND;
        return residualAcceleration(geometry, y, motion.scale(ticks))
                .scale(1.0 / (ticks * ticks));
    }
}
