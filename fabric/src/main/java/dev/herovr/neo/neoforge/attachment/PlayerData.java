package dev.herovr.neo.neoforge.attachment;

/** NeoForge keeps a player's display name until this is called; here it's asked for every time (PlayerMixin). */
public interface PlayerData {
    default void refreshDisplayName() {}
}
