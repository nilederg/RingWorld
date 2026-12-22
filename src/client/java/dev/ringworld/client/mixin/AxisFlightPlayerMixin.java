package dev.ringworld.client.mixin;

import dev.ringworld.RingWorldMod;
import dev.ringworld.client.ClientRingState;
import dev.ringworld.client.RingDistortionTuning;
import dev.ringworld.world.RingAxisCrossing;
import dev.ringworld.world.RingAxisFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class AxisFlightPlayerMixin implements RingDistortionTuning.AxisView {
    @Shadow private int positionReminder;
    @Shadow private double xLast;
    @Shadow private double yLast1;
    @Shadow private float yRotLast;
    @Shadow private float xRotLast;

    @Override public boolean ringworld$canCross() {
        var client = Minecraft.getInstance();
        return client.level != null && client.level.dimension() == net.minecraft.world.level.Level.OVERWORLD
                && client.player == (Object)this && client.getCameraEntity() == (Object)this
                && ClientRingState.geometry() != null && RingAxisFlight.eligible((LocalPlayer)(Object)this);
    }

    // A very slow ascent can cross within vanilla's movement epsilon. Ensure
    // this particular step is transmitted before changing coordinate frames.
    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void ringworld$sendAxisStep(CallbackInfo ci) {
        LocalPlayer p = (LocalPlayer)(Object)this;
        if (p.getY() > p.yo && Math.abs(p.getY() - yLast1) <= 2.0E-4 && ringworld$canCross()
                && RingAxisFlight.crossing(ClientRingState.geometry(), p.level().getMaxBuildHeight() - 1,
                        p.yo + p.getEyeHeight(), p.getEyeY())) {
            positionReminder = 19;
        }
    }

    // Send the ordinary, short final movement first. The server folds
    // that accepted step independently. The following packet is destination-local.
    @Inject(method = "sendPosition", at = @At("TAIL"))
    private void ringworld$crossAxis(CallbackInfo ci) {
        LocalPlayer p = (LocalPlayer)(Object)this;
        if (yLast1 != p.getY() || p.getY() <= p.yo || !ringworld$canCross()) return;
        var ring = ClientRingState.geometry();
        if (!RingAxisFlight.crossing(ring, p.level().getMaxBuildHeight() - 1, p.yo + p.getEyeHeight(), p.getEyeY())) return;
        RingAxisCrossing.foldEntity(ring, p, ring.physicalCenterY() - p.getEyeHeight());
        xLast = p.getX();
        yLast1 = p.getY();
        yRotLast = p.getYRot();
        xRotLast = p.getXRot();
        p.yBob = p.yBobO = yRotLast;
        p.xBob = p.xBobO = xRotLast;
        RingWorldMod.LOGGER.info("[axis-flight] client crossed to {}, yaw={} pitch={}",
                p.position(), yRotLast, xRotLast);
    }
}
