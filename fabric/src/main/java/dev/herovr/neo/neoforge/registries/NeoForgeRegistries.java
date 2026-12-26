package dev.herovr.neo.neoforge.registries;

import dev.herovr.neo.neoforge.attachment.AttachmentType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

public final class NeoForgeRegistries {
    private NeoForgeRegistries() {}
    /** Only a name: attachments go to Fabric's own registry. */
    public static final ResourceKey<Registry<AttachmentType<?>>> ATTACHMENT_TYPES = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("herovr", "attachments"));
}
