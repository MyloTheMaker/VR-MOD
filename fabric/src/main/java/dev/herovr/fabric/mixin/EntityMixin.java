package dev.herovr.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.herovr.fabric.Hooks;
import dev.herovr.neo.neoforge.attachment.EntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public class EntityMixin implements EntityData {
    /** Riding something: ticked from here instead of by the level. */
    @WrapOperation(method = "rideTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private void herovr$tick(Entity e, Operation<Void> tick) { Hooks.tick(e, () -> tick.call(e)); }
}
