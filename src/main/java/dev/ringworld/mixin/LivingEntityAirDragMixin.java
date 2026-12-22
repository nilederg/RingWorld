package dev.ringworld.mixin;

import dev.ringworld.server.RingWorldServer;
import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingGeometryLookup;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Atmospheric drag: vanilla's per-tick horizontal air-drag retention (0.91F,
 * used for both the airborne and the friction-scaled grounded branch of
 * {@code LivingEntity#travel}) is replaced by the pressure-scaled factor from
 * {@link RingGeometry}. Toroidal geometry and non-ring dimensions keep the
 * vanilla constant.
 *
 * <p>This is a single common injector that serves both sides: {@link
 * ModifyConstant} allows only one redirector per constant, so a separate
 * client twin is a startup-fatal conflict. Client geometry comes from
 * {@link RingGeometryLookup}, which the client bootstraps; server geometry
 * from {@link RingWorldServer#geometryFor}.</p>
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityAirDragMixin {
    @ModifyConstant(method = "travel(Lnet/minecraft/world/phys/Vec3;)V",
            constant = @Constant(floatValue = 0.91F))
    private float ringworld$scaleAirDrag(float vanillaRetention) {
        LivingEntity self = (LivingEntity)(Object)this;
        RingGeometry geometry;
        if (self.level() instanceof ServerLevel world) {
            if (world.dimension() != Level.OVERWORLD) return vanillaRetention;
            geometry = RingWorldServer.geometryFor(world);
        } else {
            geometry = RingGeometryLookup.clientGeometry();
        }
        if (geometry == null || geometry.toroidal()) return vanillaRetention;
        return (float)RingRotationPhysics.airDragRetention(geometry, self.getY());
    }
}
