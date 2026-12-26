package dev.herovr.fabric.mixin;

import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class MobMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void herovr$target(LivingEntity target, CallbackInfo ci) {
        if (NeoForge.EVENT_BUS.post(new LivingChangeTargetEvent((Mob) (Object) this, target)).isCanceled()) ci.cancel();
    }
}
