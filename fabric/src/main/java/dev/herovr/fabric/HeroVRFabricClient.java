package dev.herovr.fabric;

import dev.herovr.HeroVR;
import dev.herovr.client.HeroVRClient;
import dev.herovr.gear.ModContent;
import dev.herovr.neo.neoforge.client.event.ClientPlayerNetworkEvent;
import dev.herovr.neo.neoforge.client.event.ClientTickEvent;
import dev.herovr.neo.neoforge.client.event.EntityRenderersEvent;
import dev.herovr.neo.neoforge.client.event.ModelEvent;
import dev.herovr.neo.neoforge.client.event.RegisterColorHandlersEvent;
import dev.herovr.neo.neoforge.client.event.RegisterGuiLayersEvent;
import dev.herovr.neo.neoforge.client.event.RegisterKeyMappingsEvent;
import dev.herovr.neo.neoforge.client.event.RegisterMenuScreensEvent;
import dev.herovr.neo.neoforge.client.event.RenderLevelStageEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.network.PacketDistributor;
import dev.herovr.neo.neoforge.network.event.RegisterPayloadHandlersEvent;
import dev.herovr.neo.neoforge.network.handling.IPayloadContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The client half of {@link HeroVRFabric}. */
public final class HeroVRFabricClient implements ClientModInitializer {
    private static final ResourceLocation FIRST = HeroVR.id("first"), LAST = HeroVR.id("last");

    @Override
    public void onInitializeClient() {
        PacketDistributor.toServer = ClientPlayNetworking::send;
        for (var c : RegisterPayloadHandlersEvent.CLIENT) listen(c);
        new HeroVRClient(HeroVRFabric.BUS, HeroVRFabric.MOD);

        HeroVRFabric.BUS.post(new RegisterKeyMappingsEvent());
        HeroVRFabric.BUS.post(new RegisterMenuScreensEvent());
        HeroVRFabric.BUS.post(new RegisterGuiLayersEvent());
        HeroVRFabric.BUS.post(new EntityRenderersEvent.RegisterRenderers());
        HeroVRFabric.BUS.post(new RegisterColorHandlersEvent.Item());
        ModelLoadingPlugin.register(c -> c.addModels(HeroVRFabric.BUS.post(new ModelEvent.RegisterAdditional()).all));
        // NeoForge reads this from the model file
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.FROST.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.HARD_LIGHT.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.RAINBOW.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.CLOUD.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.LUMEN.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.GOO.get(), RenderType.translucent());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer r) HeroVRFabric.BUS.post(new EntityRenderersEvent.AddLayers(r));
        });

        // ours go last, with ChaosSuper's kept out where they'd get in each other's way
        for (var e : java.util.List.of(ClientTickEvents.START_CLIENT_TICK, ClientTickEvents.END_CLIENT_TICK)) {
            e.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
            e.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
        }
        ClientTickEvents.START_CLIENT_TICK.register(FIRST, mc -> ChaosSuper.before(mc, true));
        ClientTickEvents.START_CLIENT_TICK.register(LAST, mc -> {
            ChaosSuper.after(mc, true);
            NeoForge.EVENT_BUS.post(new ClientTickEvent.Pre());
            ChaosSuper.moved(mc);
        });
        ClientTickEvents.END_CLIENT_TICK.register(FIRST, mc -> ChaosSuper.before(mc, false));
        ClientTickEvents.END_CLIENT_TICK.register(LAST, mc -> {
            ChaosSuper.after(mc, false);
            NeoForge.EVENT_BUS.post(new ClientTickEvent.Post());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(() -> NeoForge.EVENT_BUS.post(new ClientPlayerNetworkEvent.LoggingOut())));
        WorldRenderEvents.AFTER_ENTITIES.register(c -> stage(RenderLevelStageEvent.Stage.AFTER_ENTITIES, c));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(c -> stage(RenderLevelStageEvent.Stage.AFTER_PARTICLES, c));
    }

    private static void stage(RenderLevelStageEvent.Stage s, WorldRenderContext c) { NeoForge.EVENT_BUS.post(new RenderLevelStageEvent(s, c.matrixStack(), c.camera(), c.tickCounter())); }

    private static <T extends CustomPacketPayload> void listen(RegisterPayloadHandlersEvent.Client<T> c) {
        ClientPlayNetworking.registerGlobalReceiver(c.type(), (p, context) -> c.handler().handle(p, new IPayloadContext(context.player())));
    }
}
