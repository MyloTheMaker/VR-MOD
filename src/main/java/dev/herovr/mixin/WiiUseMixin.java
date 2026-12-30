package dev.herovr.mixin;

import dev.herovr.client.wii.WiiInput;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** And you throw and shoot where it points. */
@Mixin(MultiPlayerGameMode.class)
public class WiiUseMixin {
    @Inject(method = "useItem", at = @At("HEAD"))
    private void herovr$borrow(Player p, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) { WiiInput.borrow(); }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void herovr$giveBack(Player p, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) { WiiInput.giveBack(); }

    /** A bow goes where the server thinks you look, so tell it first. */
    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void herovr$loose(Player p, CallbackInfo ci) {
        WiiInput.borrow();
        tell(p);
    }

    @Inject(method = "releaseUsingItem", at = @At("RETURN"))
    private void herovr$loosed(Player p, CallbackInfo ci) {
        boolean wii = dev.herovr.client.wii.Wii.playing();
        WiiInput.giveBack();
        if (wii) tell(p);
    }

    private static void tell(Player p) {
        if (dev.herovr.client.wii.Wii.playing() && p instanceof LocalPlayer me) me.connection.send(new ServerboundMovePlayerPacket.Rot(me.getYRot(), me.getXRot(), me.onGround()));
    }
}
