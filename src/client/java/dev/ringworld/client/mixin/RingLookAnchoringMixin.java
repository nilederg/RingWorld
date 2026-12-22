package dev.ringworld.client.mixin;

import dev.ringworld.client.RingLookAnchoring;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the look anchoring once per rendered frame at the head of
 * {@code renderLevel}, i.e. before that frame's {@code pick()} and camera
 * setup, so the crosshair, the hit result and the drawn view all read the same
 * yaw/pitch from the local player.
 */
@Mixin(GameRenderer.class)
abstract class RingLookAnchoringMixin {
    @Inject(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"))
    private void ringworld$anchorLookToCartesian(DeltaTracker deltaTracker, CallbackInfo ci) {
        RingLookAnchoring.frame(Minecraft.getInstance(),
                deltaTracker.getGameTimeDeltaPartialTick(true));
    }
}
