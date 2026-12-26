package dev.herovr.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.herovr.neo.neoforge.client.event.ComputeFovModifierEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayer.class)
public class FovMixin {
    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
    private float herovr$fov(float fov) { return NeoForge.EVENT_BUS.post(new ComputeFovModifierEvent((AbstractClientPlayer) (Object) this, fov)).getNewFovModifier(); }
}
