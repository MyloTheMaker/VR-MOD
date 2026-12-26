package dev.herovr.fabric.mixin;

import dev.herovr.neo.neoforge.attachment.AttachmentType;
import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public class PlayerListMixin {
    @Inject(method = "placeNewPlayer", at = @At("TAIL"))
    private void herovr$in(Connection c, ServerPlayer p, CommonListenerCookie cookie, CallbackInfo ci) {
        AttachmentType.tellAll(p, p);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void herovr$out(ServerPlayer p, CallbackInfo ci) { NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p)); }
}
