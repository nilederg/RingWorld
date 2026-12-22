package dev.ringworld.mixin;

import dev.ringworld.server.RingWorldServer;
import dev.ringworld.world.RingGeometry;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The chart's x axis is the spinward angle, so one physical metre of tangential
 * travel is R/r chart blocks. Horizontal velocity is therefore physical and the
 * physics step converts it once, here. Packet-driven and pushed moves
 * ({@code PLAYER}, pistons, shulkers) already carry chart displacements and are
 * left alone; only physics-integrated motion ({@code SELF}) is converted.
 */
@Mixin(Entity.class)
abstract class EntityTangentialScaleMixin {
    @Unique private boolean ringworld$scalingStep;

    @Inject(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"), cancellable = true)
    private void ringworld$scaleTangentialStep(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (ringworld$scalingStep || type != MoverType.SELF) return;
        Entity self = (Entity)(Object)this;
        if (!(self.level() instanceof ServerLevel world) || world.dimension() != Level.OVERWORLD) return;
        RingGeometry geometry = RingWorldServer.geometryFor(world);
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
