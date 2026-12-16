package de.lenno.dampfbar.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import org.joml.Quaternionfc;

/** The few calls that are named differently between game versions. This is 26.2. */
public final class Compat {

    private Compat() {
    }

    /** Number of the left mouse button in screen clicks (GLFW 0, SDL 1). */
    public static final int LEFT_BUTTON = 0;

    public static void rotate(PoseStack ps, Quaternionfc q) {
        ps.mulPose(q);
    }

    public static void rotate(PoseStack ps, Axis axis, float rad) {
        ps.mulPose(axis.rotation(rad));
    }

    public static Camera camera() {
        return Minecraft.getInstance().gameRenderer.mainCamera();
    }

    public static Screen screen(Minecraft mc) {
        return mc.gui.screen();
    }

    public static void setScreen(Minecraft mc, Screen s) {
        mc.gui.setScreen(s);
    }

    public static int light(BlockAndLightGetter level, BlockPos pos) {
        return LightCoordsUtil.getLightCoords(level, pos);
    }


    /** Draws translucent quads after the water. */
    /** Something drawn with the level each frame (hookahs, flicked stubs). */
    public interface WorldPass {
        void submit(PoseStack ps, SubmitNodeCollector c, net.minecraft.world.phys.Vec3 cam);
    }

    public static void collect(WorldPass pass) {
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> pass.submit(ctx.poseStack(), ctx.submitNodeCollector(), ctx.levelState().cameraRenderState.pos));
    }

    public static void uiSound(net.minecraft.sounds.SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(e, pitch, volume));
    }

    public static void hud(net.minecraft.resources.Identifier id, java.util.function.Consumer<Gfx> draw) {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(id, (g, delta) -> draw.accept(new Gfx(g)));
    }

    public static net.minecraft.client.KeyMapping key(net.minecraft.client.KeyMapping k) {
        return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(k);
    }

    public static void playerLayers(java.util.function.Function<net.minecraft.client.renderer.entity.player.AvatarRenderer<?>, net.minecraft.client.renderer.entity.layers.RenderLayer<?, ?>> make) {
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) helper.register((net.minecraft.client.renderer.entity.layers.RenderLayer) make.apply(avatar));
        });
    }

    public static void overlay(net.minecraft.world.entity.player.Player p, net.minecraft.network.chat.Component text) {
        p.sendOverlayMessage(text);
    }

    public interface Painter {
        void paint(net.minecraft.world.phys.Vec3 cam, org.joml.Quaternionf rot, PoseStack.Pose pose, VertexConsumer buf);
    }

    /**
     * Queue our quads with the things the game draws after the translucent terrain (where its
     * own particles go). Drawn before it they fill the depth buffer and cut holes into water.
     */
    public static void afterWater(RenderType type, BooleanSupplier any, Painter painter) {
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            if (!any.getAsBoolean()) return;
            SubmitNodeCollector.CustomGeometryRenderer draw = (pose, buf) -> painter.paint(ctx.levelState().cameraRenderState.pos, ctx.levelState().cameraRenderState.orientation, pose, buf);
            if (ctx.submitNodeCollector() instanceof SubmitNodeStorage storage) {
                storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(ctx.poseStack().last().copy(), type, draw));
            } else {
                ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), type, draw);
            }
        });
    }

    public static void part(SubmitNodeCollector c, ModelPart part, PoseStack ps, RenderType type, int light, int overlay, int tint) {
        c.submitModelPart(part, ps, type, light, overlay, null, tint, null);
    }
}
