package dev.ringworld.mixin;

import dev.ringworld.server.RingWorldServer;
import dev.ringworld.world.RingAxisCrossing;
import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Authoritative rotating-frame force and ring-centre fold for every entity the
 * server ticks. The force lands before the entity's own tick (and therefore
 * before vanilla gravity and drag in {@code travel}); the fold runs after it,
 * so an entity that crossed the axis comes back on the reference side.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelRotationPhysicsMixin {
    @Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void ringworld$applyRotationPhysics(Entity entity, CallbackInfo ci) {
        if (entity.isNoGravity()) return;
        ServerLevel self = (ServerLevel)(Object)this;
        if (self.dimension() != Level.OVERWORLD) return;
        RingGeometry geometry = RingWorldServer.geometryFor(self);
        if (geometry == null || geometry.toroidal()) return;
        Vec3 motion = entity.getDeltaMovement();
        entity.setDeltaMovement(motion.add(
                RingRotationPhysics.perTickDelta(geometry, entity.getY(), motion)));
    }

    @Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void ringworld$foldPastAxis(Entity entity, CallbackInfo ci) {
        ServerLevel self = (ServerLevel)(Object)this;
        if (self.dimension() != Level.OVERWORLD) return;
        RingGeometry geometry = RingWorldServer.geometryFor(self);
        if (geometry == null || geometry.toroidal()) return;
        if (!RingAxisCrossing.pastAxis(geometry, entity.getY())) return;
        RingAxisCrossing.foldEntity(geometry, entity);
        if (entity instanceof ServerPlayer player && player.connection != null) {
            player.connection.resetPosition();
            self.getChunkSource().move(player);
        }
    }
}
