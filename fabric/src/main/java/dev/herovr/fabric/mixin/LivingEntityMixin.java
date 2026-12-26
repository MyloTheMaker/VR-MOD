package dev.herovr.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.herovr.neo.neoforge.common.CommonHooks;
import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.common.damagesource.DamageContainer;
import dev.herovr.neo.neoforge.event.entity.living.LivingFallEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    /** At the same point as NeoForge asks: only for damage that would otherwise count. */
    @WrapMethod(method = "hurt")
    private boolean herovr$hurt(DamageSource source, float amount, Operation<Boolean> hurt) {
        LivingEntity me = (LivingEntity) (Object) this;
        if (me.level().isClientSide || me.isDeadOrDying() || me.isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FIRE) && me.hasEffect(MobEffects.FIRE_RESISTANCE)) return hurt.call(source, amount);
        DamageContainer d = new DamageContainer(source, amount);
        return !CommonHooks.onEntityIncomingDamage(me, d) && hurt.call(source, d.getNewDamage());
    }

    /** Players have their own (ServerPlayerMixin). */
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void herovr$die(DamageSource source, CallbackInfo ci) {
        LivingEntity me = (LivingEntity) (Object) this;
        if (!(me instanceof net.minecraft.world.entity.player.Player) && NeoForge.EVENT_BUS.post(new dev.herovr.neo.neoforge.event.entity.living.LivingDeathEvent(me, source)).isCanceled()) ci.cancel();
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void herovr$fall(float distance, float times, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (NeoForge.EVENT_BUS.post(new LivingFallEvent((LivingEntity) (Object) this)).isCanceled()) cir.setReturnValue(false);
    }
}
