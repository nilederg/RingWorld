package dev.ringworld.client;

import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingInertialLook;
import dev.ringworld.world.RingSkyCycle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Moves the local player's own look direction — the one the camera, the
 * crosshair, block/entity picking and the server all read (the entity's
 * yaw/pitch) — onto a Cartesian reference frame as the local air and gravity
 * thin out, with mouse input simply adding on top of that correction.
 *
 * <p>Runs once per rendered frame, before the frame's pick and camera, and turns
 * the look by {@link RingInertialLook#lookStep}: the signed change in the sky's
 * own (unwrapped) rotation angle since the previous frame, scaled by
 * {@link RingInertialLook#anchoringStrength}. Because the strength multiplies
 * the frame's angle <em>step</em> rather than an accumulated angle, moving up or
 * down (which changes the strength) never injects a jump and the view can never
 * outrun the stars it is supposed to be tracking.</p>
 */
public final class RingLookAnchoring {
    /**
     * A sky-angle step larger than this is a coordinate jump (teleport,
     * ring-centre fold, ring re-creation), not motion: skip this frame and
     * restart the accumulation from the new position. Genuine motion is far
     * smaller — the ring's own rotation is at most ω/20 ≈ 0.9°/tick (small ring)
     * and a 20-block/tick flight adds ≈ 0.44°/tick, so even a 2 fps frame stays
     * well under this.
     */
    public static final double MAX_FRAME_STEP_RADIANS = 1.0;

    private static LocalPlayer trackedPlayer;
    private static RingGeometry trackedGeometry;
    private static double previousSkyAngle;
    private static boolean valid;

    private RingLookAnchoring() { }

    /** Drops the accumulation so the next frame starts fresh (teardown, world switch). */
    public static void clear() {
        trackedPlayer = null;
        trackedGeometry = null;
        previousSkyAngle = 0.0;
        valid = false;
    }

    /** True when an accumulation is in progress (diagnostics/tests). */
    public static boolean active() {
        return valid;
    }

    /**
     * Applies this frame's anchoring step to the local player's look.
     *
     * @param partialTick the frame's game-time partial tick, the same value the
     *                    level renderer uses for this frame
     */
    public static void frame(Minecraft client, float partialTick) {
        LocalPlayer player = client == null ? null : client.player;
        RingGeometry geometry = player == null || client.level == null
                ? null : ClientRingState.geometry();
        if (player == null || geometry == null || geometry.toroidal()) {
            clear();
            return;
        }
        // The same position the sky's own rotation is anchored to: interpolated
        // like Camera.setup's position, so the two angles move together frame to
        // frame instead of one stepping at the tick rate.
        Vec3 eye = player.getEyePosition(partialTick);
        double skyAngle = RingSkyCycle.starFieldAngleUnwrappedRadians(
                geometry, eye.x, client.level.getGameTime() + partialTick);
        if (!valid || trackedPlayer != player || !geometry.equals(trackedGeometry)) {
            // First frame for this player/ring: adopt the current angle, don't turn.
            trackedPlayer = player;
            trackedGeometry = geometry;
            previousSkyAngle = skyAngle;
            valid = true;
            return;
        }
        double skyStep = skyAngle - previousSkyAngle;
        previousSkyAngle = skyAngle;
        if (!(Math.abs(skyStep) <= MAX_FRAME_STEP_RADIANS)) return;
        // A Sable sublevel lives in its own coordinate space, not the ring
        // chart: never rotate its occupants' view with the ring.
        double strength = SableSubLevelProbe.insideSubLevel(player)
                ? 0.0
                : RingInertialLook.anchoringStrength(geometry, eye.y, player.onGround());
        double step = RingInertialLook.lookStep(skyStep, strength);
        if (step == 0.0) return;
        float[] current = RingInertialLook.rotateAngles(player.getYRot(), player.getXRot(), step);
        // Keep the interpolation anchor turned too, so a passenger's interpolated
        // view and the next tick's packet both carry the same correction.
        float[] previous = RingInertialLook.rotateAngles(player.yRotO, player.xRotO, step);
        player.setYRot(current[0]);
        player.setXRot(current[1]);
        player.yRotO = previous[0];
        player.xRotO = previous[1];
    }
}
