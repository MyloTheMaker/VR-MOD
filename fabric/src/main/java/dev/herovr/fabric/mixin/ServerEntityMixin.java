package dev.herovr.fabric.mixin;

import dev.herovr.neo.neoforge.attachment.AttachmentType;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
public class ServerEntityMixin {
    @Shadow @Final private Entity entity;

    /** Someone sees it now, and has just been told it exists. */
    @Inject(method = "addPairing", at = @At("TAIL"))
    private void herovr$seen(ServerPlayer p, CallbackInfo ci) { AttachmentType.tellAll(entity, p); }
}
