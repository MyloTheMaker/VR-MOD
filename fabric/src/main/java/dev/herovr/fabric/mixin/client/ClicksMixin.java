package dev.herovr.fabric.mixin.client;

import dev.herovr.neo.neoforge.client.event.InputEvent;
import dev.herovr.neo.neoforge.client.event.RenderFrameEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class ClicksMixin {
    @Shadow public LocalPlayer player;
    @Shadow public ClientLevel level;
    @Shadow public HitResult hitResult;
    @Shadow protected int missTime;
    @Shadow @Final private DeltaTracker.Timer timer;

    @Unique
    private static boolean herovr$taken(boolean use) { return NeoForge.EVENT_BUS.post(new InputEvent.InteractionKeyMappingTriggered(use)).isCanceled(); }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void herovr$attack(CallbackInfoReturnable<Boolean> cir) {
        if (missTime <= 0 && hitResult != null && !player.isHandsBusy() && herovr$taken(false)) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void herovr$dig(boolean down, CallbackInfo ci) {
        if (down && missTime <= 0 && !player.isUsingItem() && hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && !level.getBlockState(b.getBlockPos()).isAir() && herovr$taken(false)) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), cancellable = true)
    private void herovr$use(CallbackInfo ci) { if (!player.isHandsBusy() && herovr$taken(true)) ci.cancel(); }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    private void herovr$frame(boolean render, CallbackInfo ci) { NeoForge.EVENT_BUS.post(new RenderFrameEvent.Pre(timer)); }
}
