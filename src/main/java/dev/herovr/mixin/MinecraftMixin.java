package dev.herovr.mixin;

import dev.herovr.ability.Abilities;
import dev.herovr.gear.Loadout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hero Vision: outlines around nearby creatures, only on your own screen. */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Shadow public LocalPlayer player;

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void herovr$heroVision(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && e != player && e instanceof LivingEntity && e.distanceToSqr(player) < 40 * 40
            && Loadout.of(player).isOn(Abilities.HERO_VISION)) cir.setReturnValue(true);
    }
}
