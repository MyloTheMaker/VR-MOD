package dev.herovr.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.herovr.neo.neoforge.attachment.PlayerData;
import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.entity.player.PlayerEvent;
import dev.herovr.neo.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerMixin implements PlayerData {
    @Inject(method = "tick", at = @At("TAIL"))
    private void herovr$tick(CallbackInfo ci) { NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post((Player) (Object) this)); }

    /** The hero name, while suited up. */
    @WrapOperation(method = "getDisplayName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    private Component herovr$name(Player p, Operation<Component> name) { return NeoForge.EVENT_BUS.post(new PlayerEvent.NameFormat(p, name.call(p))).getDisplayname(); }
}
