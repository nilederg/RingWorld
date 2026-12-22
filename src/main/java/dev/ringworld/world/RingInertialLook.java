package dev.ringworld.world;

/**
 * Anchors the player's look direction to Cartesian (inertial) space in the
 * parts of the ring where the local "down" is weak.
 *
 * <p>The canonical chart is the ring's own co-rotating frame: chart +X is the
 * spinward tangent, chart +Y is local up and chart +Z is the rotation axis.
 * A look direction held constant in chart coordinates therefore turns with the
 * tangent frame as the observer moves around the circumference or as the ring
 * spins; that is the normal situation at the surface, where gravity and air
 * hold the observer to the ring and the ring itself is the reference frame.
 * Well inside the ring both the air and the effective gravity vanish, and a
 * look direction that is still tied to the tangent frame is not physically
 * meaningful: Cartesian space is the only reference left.</p>
 *
 * <p>The blend is a single strength in {@code [0, 1]} ({@link #anchoringStrength})
 * derived from the lower of local air pressure and local effective gravity, both
 * as fractions of their surface values ({@link #surfaceAnchoring}):</p>
 *
 * <ul>
 *   <li>{@code strength == 0}: the look direction is left exactly as it is,
 *       chart-fixed. That covers the surface (full gravity, 1 atm), a player
 *       standing on the ground, flat (toroidal) geometry, and the whole bottom
 *       third of the anchoring range — the "dead zone" the remap below adds.</li>
 *   <li>{@code strength == 1}: the look direction turns with the same
 *       rotation the sky is drawn with
 *       ({@link RingSkyCycle#starFieldAngleUnwrappedRadians}), so it stays
 *       fixed in Cartesian space.</li>
 *   <li>between the two the look follows the sky's rotation at a linearly
 *       scaled rate.</li>
 * </ul>
 *
 * <p><b>The strength scales the rotation RATE, not an accumulated angle.</b>
 * The look is turned by {@code strength * (sky angle step)} each frame
 * ({@link #lookStep}). Scaling an absolute angle instead
 * ({@code angle * (1 - strength)}) makes the correction depend on the elapsed
 * time — the ring keeps turning, so the accumulated angle grows without bound
 * and any change in strength (climbing, descending) injects a step proportional
 * to that accumulated angle, which is what made vertical motion spin the view
 * far faster than the stars. A rate blend has no such term: changing altitude
 * only changes how fast the look follows the sky from then on.</p>
 *
 * <p>The rotation is about the ring's spin axis (canonical +Z) and is expressed
 * as a rotation of the look direction only, never as roll: angles are rebuilt
 * as a plain Minecraft yaw/pitch pair, whose "up" is always the local vertical,
 * so the player's feet stay below them. Callers apply it incrementally so that
 * mouse input simply adds on top of the correction and a teleport can restart
 * the accumulation without a snap.</p>
 */
public final class RingInertialLook {
    /**
     * The remapped anchoring range is {@code [MIN_RAW, 1]} over the raw
     * anchoring fraction {@code [0, 1]}: the lowest third of the raw range
     * ({@code raw <= 1/3}) maps below zero and is clamped to no motion, and the
     * rest ramps linearly to full anchoring at {@code raw == 1}.
     */
    public static final double RAW_RANGE_FLOOR = -0.5;

    private RingInertialLook() { }

    /**
     * Chart-fixed strength in {@code [0, 1]} at an eye altitude: {@code 1} at
     * the reference surface (full gravity, 1 atm) and {@code 0} where either
     * local air pressure or local effective gravity has vanished — the lower of
     * the two governs, and the result is always clamped to {@code [0, 1]}.
     *
     * <p>Air pressure is {@link RingGeometry#atmospherePressureAtY(double)}
     * (1 atm at the surface by construction, so the fraction is the pressure
     * itself). Effective gravity in the co-rotating frame is {@code omega^2 r},
     * so its fraction of the surface value is {@code r / R}
     * ({@link RingRotationPhysics#tangentialScale}). Toroidal geometry is a
     * flat torus with no spin, so it keeps the chart-fixed look.</p>
     */
    public static double surfaceAnchoring(RingGeometry geometry, double eyeY) {
        if (geometry == null || geometry.toroidal()) return 1.0;
        double atmosphere = clampUnit(geometry.atmospherePressureAtY(eyeY));
        double gravity = clampUnit(geometry.physicalRadiusAt(eyeY) / geometry.radius());
        return Math.min(atmosphere, gravity);
    }

    /**
     * How fast the look follows the sky's rotation, in {@code [0, 1]}:
     * {@code 0} = chart-fixed (no motion at all), {@code 1} = fully Cartesian.
     *
     * <p>Raw anchoring amount is {@code 1 - surfaceAnchoring(geometry, eyeY)}.
     * It is remapped from {@code [0, 1]} to {@code [-0.5, 1]} and clamped back
     * to {@code [0, 1]}, so the bottom third of the raw range produces no
     * motion at all: {@code strength = clamp(1.5 * raw - 0.5, 0, 1)}, which is
     * {@code 0} for {@code raw <= 1/3} and {@code 1} for {@code raw >= 1}.
     *
     * <p>Additionally always {@code 0} while the player is standing on the
     * ground (landing stops the motion, taking off resumes it), and for
     * non-ring or toroidal geometry.</p>
     */
    public static double anchoringStrength(RingGeometry geometry, double eyeY, boolean onGround) {
        if (geometry == null || geometry.toroidal() || onGround) return 0.0;
        double raw = 1.0 - surfaceAnchoring(geometry, eyeY);
        double remapped = raw * (1.0 - RAW_RANGE_FLOOR) + RAW_RANGE_FLOOR;
        return clampUnit(remapped);
    }

    /**
     * The look rotation for one frame: the sky's own rotation step scaled by the
     * anchoring strength. {@code strength == 0} never moves, {@code 1} turns the
     * look by exactly the sky's step (so the stars hold still in the view).
     */
    public static double lookStep(double skyAngleStepRadians, double anchoringStrength) {
        return skyAngleStepRadians * clampUnit(anchoringStrength);
    }

    /** Minecraft look vector for yaw/pitch in degrees: the entity's view vector. */
    public static double[] lookVector(float yRot, float xRot) {
        double yaw = Math.toRadians(yRot);
        double pitch = Math.toRadians(xRot);
        double horizontal = Math.cos(pitch);
        return new double[]{
                -Math.sin(yaw) * horizontal,
                -Math.sin(pitch),
                Math.cos(yaw) * horizontal
        };
    }

    /**
     * Look vector turned about the ring's spin axis (canonical +Z).
     *
     * @param surfaceAnchoring {@link #surfaceAnchoring} at the camera: 1 leaves
     *                         the vector untouched, 0 applies the whole angle
     * @param skyAngleRadians  the full rotation angle for a Cartesian-fixed
     *                         look (already a difference, when accumulating)
     */
    public static double[] anchoredLook(double lookX, double lookY, double lookZ,
                                       double skyAngleRadians, double surfaceAnchoring) {
        double scale = clampUnit(surfaceAnchoring);
        double angle = skyAngleRadians * (1.0 - scale);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new double[]{
                lookX * cos - lookY * sin,
                lookX * sin + lookY * cos,
                lookZ
        };
    }

    /**
     * Minecraft yaw/pitch, in degrees, of a unit look vector: the inverse of
     * {@code Entity.calculateViewVector(pitch, yaw)} =
     * {@code (-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))}.
     *
     * <p>At the poles the yaw is undefined; {@code previousYaw} is kept there
     * (and every yaw is returned as the equivalent angle nearest to it, so the
     * camera's reported yaw stays continuous with the entity's).</p>
     */
    public static float[] yawPitch(double lookX, double lookY, double lookZ, float previousYaw) {
        double clampedY = Math.max(-1.0, Math.min(1.0, lookY));
        float pitch = (float)Math.toDegrees(-Math.asin(clampedY));
        double horizontal = Math.hypot(lookX, lookZ);
        if (horizontal < 1.0e-6) return new float[]{previousYaw, pitch};
        double yaw = Math.toDegrees(Math.atan2(-lookX, lookZ));
        double turns = Math.rint((previousYaw - yaw) / 360.0);
        return new float[]{(float)(yaw + turns * 360.0), pitch};
    }

    /**
     * Entity yaw/pitch with the look direction turned about the ring axis by
     * {@code deltaRadians}, as {@code {yaw, pitch}} in degrees.
     *
     * <p>No roll is introduced: the result is a plain yaw/pitch pair, so the
     * entity's up vector stays the local vertical. The returned yaw is the
     * equivalent nearest {@code yRot}, which keeps it continuous.</p>
     */
    public static float[] rotateAngles(float yRot, float xRot, double deltaRadians) {
        double[] look = lookVector(yRot, xRot);
        double[] rotated = anchoredLook(look[0], look[1], look[2], deltaRadians, 0.0);
        return yawPitch(rotated[0], rotated[1], rotated[2], yRot);
    }

    private static double clampUnit(double value) {
        if (!(value > 0.0)) return 0.0;
        return Math.min(1.0, value);
    }
}
