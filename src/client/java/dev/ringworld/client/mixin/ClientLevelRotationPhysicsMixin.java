package dev.ringworld.client.mixin;

import dev.ringworld.client.ClientRingState;
import dev.ringworld.world.RingAxisCrossing;
import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirrors the server force and ring-centre fold so prediction stays consistent. */
@Mixin(ClientLevel.class)
abstract class ClientLevelRotationPhysicsMixin {
    @Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void ringworld$applyRotationPhysics(Entity entity, CallbackInfo ci) {
        if (entity.isNoGravity()) return;
        RingGeometry geometry = ClientRingState.geometry();
        if (geometry == null || geometry.toroidal()) return;
        Vec3 motion = entity.getDeltaMovement();
        entity.setDeltaMovement(motion.add(
                RingRotationPhysics.perTickDelta(geometry, entity.getY(), motion)));
    }

    @Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void ringworld$foldPastAxis(Entity entity, CallbackInfo ci) {
        RingGeometry geometry = ClientRingState.geometry();
        if (geometry == null || geometry.toroidal()) return;
        if (!RingAxisCrossing.pastAxis(geometry, entity.getY())) return;
        RingAxisCrossing.foldEntity(geometry, entity);
    }
}
