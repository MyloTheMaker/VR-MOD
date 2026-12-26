package dev.herovr.fabric.mixin.client;

import dev.herovr.neo.neoforge.client.event.ClientPlayerNetworkEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class RespawnMixin {
    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void herovr$again(ClientboundRespawnPacket packet, CallbackInfo ci) { NeoForge.EVENT_BUS.post(new ClientPlayerNetworkEvent.Clone()); }
}
