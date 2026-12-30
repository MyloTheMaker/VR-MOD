package dev.herovr.client;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.client.anim.Anims;
import dev.herovr.client.magic.Drawing;
import dev.herovr.client.magic.TomeScreen;
import dev.herovr.client.suit.SuitLooks;
import dev.herovr.client.suit.SuitScreen;
import dev.herovr.client.swing.Swing;
import dev.herovr.client.wheel.VrWheel;
import dev.herovr.client.wheel.WheelScreen;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client start-up and event wiring. */
@Mod(value = HeroVR.ID, dist = Dist.CLIENT)
public final class HeroVRClient {
    private static boolean wheelWasDown, wasReading;

    public HeroVRClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        VRClient.init();
        Net.toClient = p -> {
            switch (p) {
                case Net.Line l -> Swing.receive(l);
                case Net.Beam b -> Beams.add(b.from(), b.to(), b.color(), b.width(), b.life());
                case Net.Buzz b -> { if (b.strength() >= 0.9f) { Shake.add(b.seconds()); if (b.hands() == 2) dev.herovr.client.rgb.Lights.flash(0xFFFFFF, 5); } for (Side s : Side.values()) if (b.hands() == 2 || b.hands() == s.ordinal()) VRClient.rumble(s, b.seconds(), b.strength()); }
                case Net.Holding h -> { if (someone(h.entityId()) instanceof Player o) Anims.hold(o, h.side(), h.ability().map(Abilities::get).orElse(null)); }
                case Net.Acted a -> { if (someone(a.entityId()) instanceof Player o && Abilities.get(a.ability()) != null) Anims.act(o, a.side(), Abilities.get(a.ability())); }
                case Net.Show x -> Shows.receive(x);
                case Net.Scan x -> dev.herovr.client.holo.Holograms.scan(x.ores());
                case Net.Rune x -> dev.herovr.client.magic.Runes.add(x);
                case Net.Meter m -> { dev.herovr.ability.HeroMeter.mine = m.value(); dev.herovr.ability.HeroMeter.left = m.surge(); }
                case Net.Turn t -> VRClient.turn(t.degrees());
                case Net.Strike s -> ArmLooks.strike(s.player(), s.arm(), s.at());
                case Net.SkinData s -> SuitLooks.receive(s.hash(), s.png());
                case Net.Danger d -> Hud.danger(d.at());
                default -> {}
            }
        };
        bus.addListener(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent.class, Keys::register);
        bus.addListener(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional.class, GearRender::models);
        bus.addListener(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item.class, GearRender::tints);
        bus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(ModContent.GEAR_MENU.get(), GearScreen::new);
            e.register(ModContent.BENCH_MENU.get(), BenchScreen::new);
            e.register(ModContent.SUIT_MENU.get(), SuitScreen::new);
            e.register(ModContent.TREE_MENU.get(), TreeScreen::new);
        });
        bus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(HeroVR.id("hud"), Hud::render));
        bus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(ModContent.WEB_SHOT.get(), ThrownItemRenderer::new);
            e.registerEntityRenderer(ModContent.FIRE_BOLT.get(), c -> new ThrownItemRenderer<>(c, 1.2f, true));
            e.registerEntityRenderer(ModContent.RIFT.get(), RiftRenderer::new);
            e.registerEntityRenderer(ModContent.MECH_SUIT.get(), dev.herovr.client.mech.MechRenderer::new);
            e.registerEntityRenderer(ModContent.POWER_SHOT.get(), c -> new ThrownItemRenderer<>(c, 1f, true));
            e.registerEntityRenderer(ModContent.THROWN_SHIELD.get(), ShieldRenderer::new);
            e.registerEntityRenderer(ModContent.BOUNCER.get(), BouncerRenderer::new);
            e.registerEntityRenderer(ModContent.THROWN_AXE.get(), AxeRenderer::new);
            e.registerEntityRenderer(ModContent.MJOLNIR_ENTITY.get(), MjolnirRenderer::new);
        });
        bus.addListener(EntityRenderersEvent.AddLayers.class, e -> {
            for (var skin : e.getSkins()) if (e.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new GearLayer(r));
        });

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(ClientTickEvent.Pre.class, HeroVRClient::tick);
        game.addListener(RenderLevelStageEvent.class, HeroVRClient::draw);
        game.addListener(ClientTickEvent.Post.class, e -> VRClient.tickEnd());
        game.addListener(InputEvent.InteractionKeyMappingTriggered.class, HeroVRClient::clicks);
        game.addListener(RenderFrameEvent.Pre.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            dev.herovr.client.wii.WiiInput.frame(mc, e.getPartialTick().getRealtimeDeltaTicks());
            if (mc.player != null) Drawing.frame(mc.player);
            BodyMotion.frame(mc, e.getPartialTick().getRealtimeDeltaTicks());
        });
        game.addListener(RenderHandEvent.class, e -> FirstPersonArms.render(e));
        game.addListener(ViewportEvent.ComputeCameraAngles.class, e -> { BodyMotion.camera(e); Shake.camera(e); });
        game.addListener(RenderArmEvent.class, e -> GearRender.firstPerson(e));
        game.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, e -> { ShadowLooks.render(e); InfectedLooks.render(e); });
        game.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> { clear(); dev.herovr.client.holo.Waypoints.clear(); });
        game.addListener(ClientPlayerNetworkEvent.Clone.class, e -> clear());
        game.addListener(ComputeFovModifierEvent.class, e -> {
            // running that fast would stretch the view all the way
            if (Loadout.of(e.getPlayer()).isOn(Abilities.SUPER_SPEED)) e.setNewFovModifier(Math.min(e.getNewFovModifier(), 1.18f));
            // a little speed stretch while swinging (flat screen only; VR ignores it)
            if (Swing.swinging() || Flight.coasting())
                e.setNewFovModifier(e.getNewFovModifier() * (float) (1 + Math.min(0.18, Math.max(0, e.getPlayer().getDeltaMovement().length() - 0.8) * 0.08)));
        });
    }

    private static net.minecraft.world.entity.Entity someone(int id) { return Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id); }

    private static void clear() {
        told = null;
        Swing.clear();
        Grip.clear();
        BodyMotion.clear();
        Beams.clear();
        Drawing.clear();
        Anims.clear();
        SuitLooks.clear();
        Hud.clear();
        Cooling.clear();
        Shows.clear();
        TechLooks.clear();
        dev.herovr.client.mech.MechLooks.clear();
        dev.herovr.client.mech.SuitShows.clear();
        dev.herovr.client.holo.Holograms.clear();
        dev.herovr.client.magic.Runes.clear();
        Comic.clear();
        Trails.clear();
        Shake.clear();
        dev.herovr.ability.HeroMeter.mine = dev.herovr.ability.HeroMeter.left = 0;
        VrWheel.close(false);
    }

    private static void tick(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        dev.herovr.client.wii.Wii.tick();
        dev.herovr.client.wii.WiiInput.tick(mc);
        dev.herovr.client.rgb.Lights.tick(mc);
        if (mc.player == null || mc.level == null) { PowerInput.tick(mc); VRClient.joinForTest(mc); return; }
        if (mc.isPaused()) return;
        dev.herovr.client.swing.Tumble.tickStart();
        VRClient.tick();
        keys(mc);
        VrWheel.tick();
        Grip.tick(mc.player);
        PowerInput.tick(mc);
        Swing.tick(mc.player);
        Flight.tick(mc.player);
        Grip.move(mc.player);
        BodyMotion.tick(mc);
        Gestures.tick(mc.player);
        HandButtons.feel(mc.player);
        Anims.tick(mc);
        SuitLooks.tick(mc);
        FirstPersonArms.tick(mc.player);
        WindSound.tick(mc.player);
        Beams.tick();
        Hud.tick();
        Shows.tick();
        TechLooks.tick();
        dev.herovr.client.mech.MechLooks.tick(mc);
        dev.herovr.client.mech.SuitShows.tick();
        dev.herovr.client.holo.Holograms.tick(mc.player);
        dev.herovr.client.magic.Runes.tick();
        Comic.tick();
        Trails.tick(mc);
        Shake.tick();
        if (dev.herovr.ability.HeroMeter.left > 0) dev.herovr.ability.HeroMeter.left--;
    }

    public static void surge(LocalPlayer p) {
        if (dev.herovr.ability.HeroMeter.mine >= dev.herovr.ability.HeroMeter.FULL) {
            Cooling.clear();
            PacketDistributor.sendToServer(new Net.Action(6));
        } else if (dev.herovr.ability.HeroMeter.left <= 0) p.displayClientMessage(Component.translatable("message.herovr.meter", (int) dev.herovr.ability.HeroMeter.mine), true);
    }

    /** What the server was last told about the hammer's armor. */
    private static Boolean told;

    private static void keys(Minecraft mc) {
        boolean armor = dev.herovr.HeroConfig.HAMMER_ARMOR.get();
        if (told == null || told != armor) { told = armor; PacketDistributor.sendToServer(new Net.Action(armor ? 8 : 9)); }
        // others see you reading
        boolean reading = mc.screen instanceof TomeScreen;
        if (reading != wasReading) PacketDistributor.sendToServer(new Net.Action(reading ? 3 : 4));
        wasReading = reading;
        while (Keys.SURGE.consumeClick()) surge(mc.player);
        while (Keys.HAMMER.consumeClick()) PacketDistributor.sendToServer(new Net.Action(7));
        while (Keys.GEAR.consumeClick()) PacketDistributor.sendToServer(new Net.Action(0));
        while (Keys.SETTINGS.consumeClick()) mc.setScreen(new SettingsScreen(null));
        while (Keys.SUIT.consumeClick()) {
            if (Loadout.of(mc.player).item(GearSlot.SUIT) != null) new dev.herovr.client.wheel.WheelEntry(Abilities.SUIT_UP).choose(mc.player, false);
            else mc.player.displayClientMessage(Component.translatable("message.herovr.no_suit"), true);
        }
        while (Keys.TOME.consumeClick()) {
            if (Loadout.of(mc.player).item(GearSlot.TOME) != null || mc.player.isHolding(ModContent.TOME.get())) mc.setScreen(new TomeScreen());
            else mc.player.displayClientMessage(Component.translatable("message.herovr.no_tome"), true);
        }
        while (Keys.POWERS.consumeClick()) {
            boolean on = !Loadout.of(mc.player).powers();
            PacketDistributor.sendToServer(new Net.Action(on ? 1 : 2));
            mc.player.displayClientMessage(Component.translatable(on ? "message.herovr.powers_on" : "message.herovr.powers_off"), true);
        }
        boolean tapped = false; // quicker than a tick
        while (Keys.WHEEL.consumeClick()) tapped = true;
        boolean down = (tapped || Keys.WHEEL.isDown()) && mc.screen == null;
        if (down && !wheelWasDown) {
            if (Loadout.of(mc.player).isBare()) mc.player.displayClientMessage(Component.translatable("message.herovr.no_gear"), true);
            else if (VRClient.standing()) {
                // bound to a controller button: your main hand points and gets the ability
                Side main = dev.herovr.vr.VR.sideOf(mc.player, InteractionHand.MAIN_HAND);
                VrWheel.open(main, main);
            } else mc.setScreen(new WheelScreen());
        } else if (!down && wheelWasDown && VRClient.standing()) VrWheel.close(true);
        wheelWasDown = down;
    }

    private static void clicks(InputEvent.InteractionKeyMappingTriggered e) {
        if ((e.isUseItem() && PowerInput.mouseDrives(Side.RIGHT)) || (e.isAttack() && PowerInput.mouseDrives(Side.LEFT))) {
            PowerInput.clicked(e.isUseItem() ? Side.RIGHT : Side.LEFT);
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    private static void draw(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Beams.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            ArmLooks.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            HeldLooks.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            GearRender.orbit(e.getPoseStack(), buffers, e.getCamera(), partial);
            Trails.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            dev.herovr.client.magic.Runes.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            Shows.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            Comic.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            TechLooks.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            dev.herovr.client.mech.MechLooks.world(e.getPoseStack(), buffers, e.getCamera(), partial);
            dev.herovr.client.mech.SuitShows.render(e.getPoseStack(), buffers, e.getCamera(), partial);
            buffers.endBatch();
            dev.herovr.client.holo.Holograms.render(e.getPoseStack(), buffers, e.getCamera(), mc.player, partial);
            Drawing.render(e.getPoseStack(), buffers, e.getCamera(), mc.player, partial);
            GearRender.vrHands(mc.player, e.getPoseStack(), buffers);
            dev.herovr.client.wii.Wii.render(e.getPoseStack(), buffers, e.getCamera(), mc.player, partial);
            buffers.endBatch();
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            VrWheel.render(buffers, e.getCamera(), partial);
        }
    }
}
