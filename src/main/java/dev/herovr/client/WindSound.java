package dev.herovr.client;

import dev.herovr.client.swing.Swing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** One continuous rush of wind that follows your speed, instead of a sound every few ticks. */
final class WindSound extends AbstractTickableSoundInstance {
    private static WindSound playing;
    private final LocalPlayer player;

    private WindSound(LocalPlayer p) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        player = p;
        looping = true;
        delay = 0;
        volume = 0.01f;
        relative = true;
    }

    private static float want(LocalPlayer p) {
        if (!Swing.swinging() && !Swing.zipping() && !Flight.coasting() && !Flight.flying()) return 0;
        return (float) Mth.clamp((p.getDeltaMovement().length() - 0.45) * 0.28, 0, 0.6);
    }

    static void tick(LocalPlayer p) {
        if (playing != null && (playing.isStopped() || playing.player != p)) playing = null;
        if (playing == null && want(p) > 0.02f) Minecraft.getInstance().getSoundManager().play(playing = new WindSound(p));
    }

    @Override public boolean canStartSilent() { return true; }

    @Override
    public void tick() {
        float want = want(player);
        volume += (want - volume) * 0.15f;
        pitch = 0.9f + volume * 0.9f;
        if (player.isRemoved() || (want == 0 && volume < 0.012f)) stop();
    }
}
