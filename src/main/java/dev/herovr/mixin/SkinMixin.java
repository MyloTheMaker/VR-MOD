package dev.herovr.mixin;

import dev.herovr.client.suit.SuitLooks;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A suited-up player wears their suit's skin: model, first-person arms and Vivecraft's hands all ask here. */
@Mixin(AbstractClientPlayer.class)
public class SkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void herovr$suit(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin s = SuitLooks.skin((AbstractClientPlayer) (Object) this);
        if (s != null) cir.setReturnValue(s);
    }
}
