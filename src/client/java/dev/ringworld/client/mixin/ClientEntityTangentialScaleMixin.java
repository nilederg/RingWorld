package dev.ringworld.client.mixin;

import dev.ringworld.client.ClientRingState;
import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client mirror of the tangential chart conversion in {@code Entity.move}. */
@Mixin(Entity.class)
abstract class ClientEntityTangentialScaleMixin {
    @Unique private boolean ringworld$scalingStep;

    @Inject(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"), cancellable = true)
    private void ringworld$scaleTangentialStep(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (ringworld$scalingStep || type != MoverType.SELF) return;
        Entity self = (Entity)(Object)this;
        if (!(self.level() instanceof ClientLevel)) return;
        RingGeometry geometry = ClientRingState.geometry();
        double factor = RingRotationPhysics.tangentialDisplacementFactor(geometry, self.getY());
        if (factor == 1.0) return;
        ringworld$scalingStep = true;
        try {
            self.move(type, new Vec3(movement.x * factor, movement.y, movement.z));
        } finally {
            ringworld$scalingStep = false;
        }
        ci.cancel();
    }
}
