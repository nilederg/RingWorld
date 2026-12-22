package dev.ringworld.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Crossing the ring centre.
 *
 * <p>The chart's radial coordinate {@code r = physicalRadiusAt(y)} turns
 * negative past the axis; the embedding {@code (z, r cos theta, r sin theta)}
 * then double-covers the cylinder and mirrors geometry. A point at
 * {@code (x, y)} with {@code y > physicalCenterY()} is physically the point
 * {@code (x + C/2, 2 * physicalCenterY() - y)} on the reference side, so
 * folding keeps every entity in the single chart where r > 0.</p>
 *
 * <p>The fold is a coordinate identification at the same instant, so the
 * physical state is unchanged. Across it the chart's tangent basis keeps its
 * x and z directions and reverses y (the sign flip of r is cancelled by the
 * half-turn in theta), so the tangential velocity carries over and only the
 * radial component flips: angular momentum {@code r * v_theta} and speed stay
 * continuous, the look pitch mirrors and the yaw is untouched. That also means
 * no camera roll or input inversion is needed on the far side.</p>
 */
public final class RingAxisCrossing {
    private RingAxisCrossing() { }

    /** True once the chart position has reached or passed the ring centre. */
    public static boolean pastAxis(RingGeometry geometry, double y) {
        return geometry.physicalRadiusAt(y) <= 0.0;
    }

    /** Chart position of the same physical point on the reference side. */
    public static Vec3 foldedPosition(RingGeometry geometry, double x, double y, double z) {
        return foldedPosition(geometry, x, y, z, geometry.physicalCenterY());
    }

    /**
     * Chart position folded about {@code pivotY}: the row that stays fixed.
     * Entity positions fold about the centre; a player whose crossing is judged
     * at the eye passes {@code centre - eyeHeight} so the eye mirrors exactly.
     */
    public static Vec3 foldedPosition(RingGeometry geometry, double x, double y, double z, double pivotY) {
        double half = geometry.circumferenceBlocks() * 0.5;
        return new Vec3(geometry.wrapX(x + half), 2.0 * pivotY - y, z);
    }

    /** Frame velocity of the same physical motion after the fold. */
    public static Vec3 foldedVelocity(Vec3 velocity) {
        return new Vec3(velocity.x, -velocity.y, velocity.z);
    }

    /** Look pitch of the same physical look direction after the fold; yaw is unchanged. */
    public static float foldedPitch(float pitch) {
        return -pitch;
    }

    /** Folds an entity's position, velocity, look pitch and interpolation anchors. */
    public static void foldEntity(RingGeometry geometry, Entity entity) {
        foldEntity(geometry, entity, geometry.physicalCenterY());
    }

    /** Folds an entity about {@code pivotY}; see {@link #foldedPosition}. */
    public static void foldEntity(RingGeometry geometry, Entity entity, double pivotY) {
        Vec3 position = foldedPosition(geometry, entity.getX(), entity.getY(), entity.getZ(), pivotY);
        Vec3 previous = foldedPosition(geometry, entity.xo, entity.yo, entity.zo, pivotY);
        Vec3 older = foldedPosition(geometry, entity.xOld, entity.yOld, entity.zOld, pivotY);
        entity.xo = previous.x;
        entity.yo = previous.y;
        entity.zo = previous.z;
        entity.xOld = older.x;
        entity.yOld = older.y;
        entity.zOld = older.z;
        entity.setPos(position.x, position.y, position.z);
        entity.setDeltaMovement(foldedVelocity(entity.getDeltaMovement()));
        entity.setXRot(foldedPitch(entity.getXRot()));
        entity.xRotO = foldedPitch(entity.xRotO);
        entity.resetFallDistance();
    }
}
