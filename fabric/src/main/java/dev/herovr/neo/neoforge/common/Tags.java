package dev.herovr.neo.neoforge.common;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

public final class Tags {
    private Tags() {}
    public static final class EntityTypes { public static final TagKey<EntityType<?>> BOSSES = ConventionalEntityTypeTags.BOSSES; }
    public static final class Blocks { public static final TagKey<Block> ORES = ConventionalBlockTags.ORES; }
}
