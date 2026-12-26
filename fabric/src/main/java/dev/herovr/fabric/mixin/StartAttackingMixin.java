package dev.herovr.fabric.mixin;

import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.entity.living.LivingChangeTargetEvent;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StartAttacking.class)
public class StartAttackingMixin {
    /** Piglins, wardens and the like pick their targets here instead. */
    @ModifyVariable(method = "create(Ljava/util/function/Predicate;Ljava/util/function/Function;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;", at = @At("HEAD"), argsOnly = true)
    private static Function<Mob, Optional<? extends LivingEntity>> herovr$target(Function<Mob, Optional<? extends LivingEntity>> find) {
        return mob -> find.apply(mob).filter(t -> !NeoForge.EVENT_BUS.post(new LivingChangeTargetEvent(mob, t)).isCanceled());
    }
}
