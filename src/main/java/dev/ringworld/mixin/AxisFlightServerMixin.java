package dev.ringworld.mixin;

import dev.ringworld.RingWorldMod;
import dev.ringworld.server.RingWorldServer;
import dev.ringworld.world.RingAxisCrossing;
import dev.ringworld.world.RingAxisFlight;
import dev.ringworld.world.RingRotationPhysics;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fold only an accepted movement step in this player's own camera, never a teleport. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class AxisFlightServerMixin {
    @Shadow public ServerPlayer player;
    @Shadow public abstract void resetPosition();
    @Unique private double ringworld$previousEye;

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void ringworld$beforeFlightStep(CallbackInfo ci) {
        ringworld$previousEye = player.getEyeY();
    }

    // Only the accepted, on-foot branch commits lastGoodZ. The correction
    // and mounted branches must never trigger the change of chart.
    @Inject(method = "handleMovePlayer", at = @At(value = "FIELD",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;lastGoodZ:D",
            opcode = org.objectweb.asm.Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void ringworld$afterFlightStep(CallbackInfo ci) {
        var world = player.serverLevel();
        if (world.dimension() != Level.OVERWORLD
                || player.getCamera() != player || !RingAxisFlight.eligible(player)) return;
        var ring = RingWorldServer.geometryFor(world);
        if (!RingAxisFlight.crossing(ring, world.getMaxBuildHeight() - 1, ringworld$previousEye, player.getEyeY())) return;
        RingAxisCrossing.foldEntity(ring, player, ring.physicalCenterY() - player.getEyeHeight());
        resetPosition();
        world.getChunkSource().move(player);
        RingWorldMod.LOGGER.info("[axis-flight] server crossed to {}", player.position());
    }

    /**
     * Vanilla allows about ten chart blocks per packet (300 while fall flying)
     * measured in chart blocks. Near the axis the chart is many times denser
     * than the metric, so a physically slow crossing legitimately slides tens
     * of chart blocks per tick; exempt that corridor from the speed check.
     */
    @Redirect(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean ringworld$allowAxisChartSlide(GameRules rules, GameRules.Key<GameRules.BooleanValue> key) {
        boolean value = rules.getBoolean(key);
        if (value || key != GameRules.RULE_DISABLE_ELYTRA_MOVEMENT_CHECK) return value;
        var world = player.serverLevel();
        if (world.dimension() != Level.OVERWORLD) return false;
        var ring = RingWorldServer.geometryFor(world);
        if (ring == null || ring.toroidal()) return false;
        return RingRotationPhysics.tangentialDisplacementFactor(ring, player.getY()) > 4.0;
    }
}
