package dev.ringworld.world;

import net.minecraft.world.entity.player.Player;

/**
 * Diameter flight plumbing: who may cross the ring centre and when the eye
 * crosses it. The fold itself lives in {@link RingAxisCrossing}, which is also
 * what folds every other entity.
 */
public final class RingAxisFlight {
    private RingAxisFlight() {}

    public static boolean eligible(Player player) {
        return player.isAlive() && !player.isPassenger() && !player.isVehicle()
                && (player.isSpectator() || player.isFallFlying() || (player.isCreative() && player.getAbilities().flying));
    }

    public static boolean crossing(RingGeometry ring, double worldTop, double previousEye, double eye) {
        double centre = ring.physicalCenterY();
        // Leave headroom for the player on both sides, including a fast spectator step.
        return !ring.toroidal() && centre > worldTop + 32 && previousEye < centre && eye >= centre
                && eye - previousEye <= 24.0;
    }

    /**
     * A new tracking pair can start with the mover's last transmitted position,
     * still on the departing side. Absolute player updates on the arriving side
     * must use the observer's chart. Never interpolate across hemispheres.
     */
    public static double remoteArrivalX(RingGeometry ring, double observerX, double previousX, double targetX) {
        double nearby = ring.nearestImageX(targetX, observerX);
        return Math.abs(nearby - previousX) >= ring.circumferenceBlocks() * 0.25
                ? nearby : Double.NaN;
    }

    public static double glideCosine(double normalizedDot) {
        return Math.max(-1.0, Math.min(1.0, normalizedDot));
    }

    public static double smooth(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t * t * (3 - 2 * t);
    }
}
