package dev.jvthecoder.tdcore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.net.TdNetwork;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * The visible portal over each Spawn Portal block: an animated rift standing on the block and facing the
 * Heart, with a violet halo behind it, sparks drifting out and a low hum. A Portal that isn't open yet
 * shows the same rift, dark and quiet; when its round comes it lights up over about a second. Positions and open state come with the wave HUD packet, so nothing is stored in the block.
 */
@EventBusSubscriber(modid = TdCore.MOD_ID, value = Dist.CLIENT)
public final class PortalEffects {
    private static final float OPEN_WIDTH = 2.6F;
    private static final float OPEN_HEIGHT = 3.4F;
    /** Brightness of a Portal that isn't open yet: same size, darker and still. */
    private static final float CLOSED_SIZE = 0.35F;
    private static final double DRAW_RANGE = 128.0;
    private static final double PARTICLE_RANGE = 48.0;
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.48F, 0.25F, 0.89F), 1.2F);
    private static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(0.79F, 0.65F, 1.0F), 0.8F);

    /** How open each portal is now, 0.35 (dormant) to 1 (open), eased toward its target every tick. */
    private static final Map<BlockPos, float[]> OPENNESS = new HashMap<>();

    private PortalEffects() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        WaveHudPayload hud = TdNetwork.clientHud();
        ClientLevel level = mc.level;
        if (hud == null || level == null || mc.player == null || mc.isPaused()) {
            if (hud == null) {
                OPENNESS.clear();
            }
            return;
        }
        RandomSource random = level.getRandom();
        OPENNESS.keySet().removeIf(pos -> hud.portals().stream().noneMatch(p -> p.pos().equals(pos)));
        for (WaveHudPayload.PortalView portal : hud.portals()) {
            float[] open = OPENNESS.computeIfAbsent(portal.pos(), p -> new float[]{portal.open() ? 1F : CLOSED_SIZE, 0F});
            open[1] = open[0];
            float target = portal.open() ? 1F : CLOSED_SIZE;
            open[0] += (target - open[0]) * 0.08F;
            if (Math.abs(target - open[0]) < 0.002F) {
                open[0] = target;
            }
            if (!level.getBlockState(portal.pos()).is(dev.jvthecoder.tdcore.registry.TdRegistries.SPAWN_PORTAL.get())) {
                continue;
            }
            Vec3 center = center(portal.pos());
            if (center.distanceToSqr(mc.player.position()) > PARTICLE_RANGE * PARTICLE_RANGE) {
                continue;
            }
            float yaw = yawToward(portal.pos(), hud.core());
            Vec3 right = new Vec3(Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3 out = new Vec3(Math.sin(yaw), 0, Math.cos(yaw));
            float w = OPEN_WIDTH / 2;
            float h = OPEN_HEIGHT / 2;
            int count = open[0] > 0.9F ? 3 : 1;
            for (int i = 0; i < count; i++) {
                // A point on the rim, drifting out toward the Heart; and sparks pulled into the middle.
                double a = random.nextDouble() * Math.PI * 2;
                Vec3 rim = center.add(right.scale(Math.cos(a) * w)).add(0, Math.sin(a) * h, 0);
                level.addParticle(i == 0 ? VIOLET : LILAC, rim.x, rim.y, rim.z, 0, 0, 0);
                if (open[0] > 0.9F && random.nextInt(3) == 0) {
                    Vec3 v = out.scale(0.04 + random.nextDouble() * 0.04);
                    level.addParticle(ParticleTypes.REVERSE_PORTAL, rim.x, rim.y, rim.z, v.x, 0.01, v.z);
                }
            }
            if (open[0] > 0.9F && random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.PORTAL, center.x + out.x * 0.6, center.y - h * 0.5, center.z + out.z * 0.6,
                        -out.x * 0.6, random.nextDouble() * 0.6, -out.z * 0.6);
            }
            if (open[0] > 0.9F && random.nextInt(140) == 0) {
                level.playLocalSound(center.x, center.y, center.z, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS,
                        0.25F, 0.6F + random.nextFloat() * 0.2F, false);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        WaveHudPayload hud = TdNetwork.clientHud();
        if (hud == null || mc.level == null || hud.portals().isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = mc.level.getGameTime() + partial;
        TextureAtlasSprite rift = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TdCore.id("block/portal_rift"));
        TextureAtlasSprite glow = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TdCore.id("block/portal_glow"));
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        // The rift is solid (cutout: its ragged edge is see-through, the swirl is not); only the halo blends.
        RenderType solid = RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
        RenderType halo = RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
        PoseStack pose = event.getPoseStack();

        for (WaveHudPayload.PortalView portal : hud.portals()) {
            if (!mc.level.getBlockState(portal.pos()).is(dev.jvthecoder.tdcore.registry.TdRegistries.SPAWN_PORTAL.get())) {
                continue;
            }
            float[] state = OPENNESS.get(portal.pos());
            float open = state == null ? (portal.open() ? 1F : CLOSED_SIZE) : Mth.lerp(partial, state[1], state[0]);
            Vec3 center = center(portal.pos());
            if (center.distanceToSqr(cam) > DRAW_RANGE * DRAW_RANGE) {
                continue;
            }
            float pulse = 1F + 0.035F * Mth.sin(time * 0.12F + portal.pos().hashCode());
            float w = OPEN_WIDTH * pulse;
            float h = OPEN_HEIGHT * pulse;
            int shade = (int) (255 * open);
            int tint = 0xFF000000 | shade << 16 | shade << 8 | shade;
            int glowAlpha = (int) (190 * Mth.clamp(0.4F + 0.6F * (open - CLOSED_SIZE) / (1F - CLOSED_SIZE), 0F, 1F));

            pose.pushPose();
            pose.translate(center.x - cam.x, center.y - cam.y, center.z - cam.z);
            pose.mulPose(Axis.YP.rotation(yawToward(portal.pos(), hud.core())));
            PoseStack.Pose p = pose.last();
            quad(buffers.getBuffer(solid), p, rift, w, h, 0F, tint);
            // The halo, larger, just behind the rift on both sides.
            quad(buffers.getBuffer(halo), p, glow, w * 1.45F, h * 1.3F, -0.03F, glowAlpha << 24 | 0xFFFFFF);
            pose.popPose();
        }
        buffers.endBatch(solid);
        buffers.endBatch(halo);
    }

    /** The middle of the rift, floating just above the small Portal block. */
    private static Vec3 center(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.45 + OPEN_HEIGHT / 2, pos.getZ() + 0.5);
    }

    /** Rotation about Y that turns the rift's face toward the Heart. */
    private static float yawToward(BlockPos portal, BlockPos core) {
        double dx = core.getX() - portal.getX();
        double dz = core.getZ() - portal.getZ();
        if (dx == 0 && dz == 0) {
            return 0F;
        }
        return (float) Math.atan2(dx, dz);
    }

    private static void quad(VertexConsumer c, PoseStack.Pose p, TextureAtlasSprite sprite, float w, float h, float z, int argb) {
        float x0 = -w / 2;
        float x1 = w / 2;
        float y0 = -h / 2;
        float y1 = h / 2;
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        int light = 0xF000F0;
        // One face: both render types draw it from either side (no culling).
        c.addVertex(p, x0, y0, z).setColor(argb).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        c.addVertex(p, x1, y0, z).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        c.addVertex(p, x1, y1, z).setColor(argb).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        c.addVertex(p, x0, y1, z).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
    }
}
