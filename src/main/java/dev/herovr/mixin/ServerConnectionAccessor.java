package dev.herovr.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** So swinging and hovering don't get you kicked for "flying" on servers with allow-flight off. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerConnectionAccessor {
    @Accessor("aboveGroundTickCount")
    void herovr$setAboveGroundTicks(int ticks);
}
