package org.bruskych.finesse_races.client.vfx.afterimage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.client.render.player.RaceLimbGeometryBuilder;
import org.bruskych.finesse_races.client.render.player.RaceModelCache;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerAppearanceProfile;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerBodyPart;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerLimbProfile;
import org.bruskych.finesse_races.gameplay.races.vfx.AfterimageConfig;

import java.util.List;

/**
 * Renders all active {@link AfterimageInstance} ghost silhouettes in the world,
 * reusing {@link RaceModelCache} so custom race heights and limb proportions match accurately.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AfterimageRenderer {

    // Lazily baked reusable vanilla player models (avoid per-frame allocations)
    private static PlayerModel<AbstractClientPlayer> wideModel;
    private static PlayerModel<AbstractClientPlayer> slimModel;

    /**
     * Prevents instantiation of this client renderer.
     */
    private AfterimageRenderer() {
    }

    /**
     * Releases cached vanilla models (called on disconnect or resource reload).
     */
    public static void clearModels() {
        wideModel = null;
        slimModel = null;
    }

    /**
     * Draws all active translucent silhouettes after regular entities are rendered.
     */
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        List<AfterimageInstance> active = AfterimageManager.getActive();
        if (active.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        for (int i = 0; i < active.size(); i++) {
            renderInstance(active.get(i), poseStack, bufferSource, camPos, partialTick);
        }

        bufferSource.endBatch();
    }

    /**
     * Renders a single shaking, fading silhouette at its world coordinates.
     */
    private static void renderInstance(
            AfterimageInstance inst,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            Vec3 camPos,
            float partialTick
    ) {
        float alpha = inst.getAlpha(partialTick);
        if (alpha <= 0.01F) {
            return;
        }

        AfterimageConfig cfg = inst.config;
        PlayerModel<AbstractClientPlayer> model = getOrCreateModel(inst.slim);
        poseModel(model, inst);

        float shakeX = 0.0F;
        float shakeZ = 0.0F;
        if (cfg.getShakeIntensity() > 0.0F) {
            float time = (inst.getAgeTicks() + partialTick) * 1.7F;
            shakeX = Mth.sin(time * 23.0F + (inst.randomSeed & 0xFF)) * cfg.getShakeIntensity();
            shakeZ = Mth.cos(time * 29.0F + ((inst.randomSeed >> 8) & 0xFF)) * cfg.getShakeIntensity();
        }

        PlayerAppearanceProfile profile = inst.race.getAppearanceProfile();

        poseStack.pushPose();
        poseStack.translate(inst.x - camPos.x + shakeX, inst.y - camPos.y, inst.z - camPos.z + shakeZ);

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - inst.bodyYaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        float verticalOffset = profile.getVerticalOffsetPixels();
        if (verticalOffset != 0.0F) {
            poseStack.translate(0.0F, -verticalOffset / 16.0F, 0.0F);
        }

        float r = cfg.getRed();
        float g = cfg.getGreen();
        float b = cfg.getBlue();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        if (cfg.getTexture() != null) {
            // Fast path: custom 64x64 silhouette texture rendered in a single draw call with race proportions
            applyRaceScale(model, profile, inst.slim);
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(cfg.getTexture(), false));
            model.head.render(poseStack, consumer, light, overlay, r, g, b, alpha);
            model.body.render(poseStack, consumer, light, overlay, r, g, b, alpha);
            model.rightArm.render(poseStack, consumer, light, overlay, r, g, b, alpha);
            model.leftArm.render(poseStack, consumer, light, overlay, r, g, b, alpha);
            model.rightLeg.render(poseStack, consumer, light, overlay, r, g, b, alpha);
            model.leftLeg.render(poseStack, consumer, light, overlay, r, g, b, alpha);
        } else {
            // Fallback path: player's own skin + baked custom race limbs
            RaceLimbGeometryBuilder.BakedRaceLimbs baked = profile.hasAnyReplacedParts()
                    ? RaceModelCache.getOrBuild(inst.race, inst.slim)
                    : null;
            renderPartOrCustom(poseStack, bufferSource, model.head, baked != null ? baked.head() : null,
                    profile.replacesHead(), inst.resolvedTextures.headTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
            renderPartOrCustom(poseStack, bufferSource, model.body, baked != null ? baked.body() : null,
                    profile.replacesBody(), inst.resolvedTextures.bodyTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
            renderPartOrCustom(poseStack, bufferSource, model.rightArm, baked != null ? baked.rightArm() : null,
                    profile.replacesArms(), inst.resolvedTextures.armsTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
            renderPartOrCustom(poseStack, bufferSource, model.leftArm, baked != null ? baked.leftArm() : null,
                    profile.replacesArms(), inst.resolvedTextures.armsTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
            renderPartOrCustom(poseStack, bufferSource, model.rightLeg, baked != null ? baked.rightLeg() : null,
                    profile.replacesLegs(), inst.resolvedTextures.legsTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
            renderPartOrCustom(poseStack, bufferSource, model.leftLeg, baked != null ? baked.leftLeg() : null,
                    profile.replacesLegs(), inst.resolvedTextures.legsTexture(), inst.skinTexture, light, overlay, r, g, b, alpha);
        }

        poseStack.popPose();
    }

    /**
     * Scales vanilla model limbs to match the race's appearance profile when drawing a single-texture silhouette.
     */
    private static void applyRaceScale(PlayerModel<AbstractClientPlayer> model, PlayerAppearanceProfile profile, boolean slim) {
        if (!profile.hasVisualModifications()) {
            return;
        }
        float armW = slim ? 3.0F : 4.0F;
        scalePart(model.head, profile.getPart(PlayerBodyPart.HEAD), 8.0F, 8.0F, 8.0F);
        scalePart(model.body, profile.getPart(PlayerBodyPart.BODY), 8.0F, 12.0F, 4.0F);
        scalePart(model.rightArm, profile.getPart(PlayerBodyPart.RIGHT_ARM), armW, 12.0F, 4.0F);
        scalePart(model.leftArm, profile.getPart(PlayerBodyPart.LEFT_ARM), armW, 12.0F, 4.0F);
        scalePart(model.rightLeg, profile.getPart(PlayerBodyPart.RIGHT_LEG), 4.0F, 12.0F, 4.0F);
        scalePart(model.leftLeg, profile.getPart(PlayerBodyPart.LEFT_LEG), 4.0F, 12.0F, 4.0F);
    }

    /**
     * Applies width, length, and depth scale factors to a single {@link ModelPart}.
     */
    private static void scalePart(ModelPart part, PlayerLimbProfile limb, float baseW, float baseH, float baseD) {
        if (limb.isModified()) {
            part.xScale = PlayerLimbProfile.computeScale(baseW, limb.getWidthDelta());
            part.yScale = PlayerLimbProfile.computeScale(baseH, limb.getLengthDelta());
            part.zScale = PlayerLimbProfile.computeScale(baseD, limb.getDepthDelta());
        }
    }

    /**
     * Draws either the baked custom race limb or the vanilla limb with translucent ghost tinting.
     */
    private static void renderPartOrCustom(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            ModelPart vanillaPart,
            ModelPart customPart,
            boolean replaces,
            ResourceLocation customTexture,
            ResourceLocation fallbackSkin,
            int light,
            int overlay,
            float r, float g, float b, float alpha
    ) {
        if (replaces && customPart != null && customTexture != null) {
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(customTexture, false));
            customPart.copyFrom(vanillaPart);
            customPart.render(poseStack, consumer, light, overlay, r, g, b, alpha);
        } else {
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(fallbackSkin, false));
            vanillaPart.render(poseStack, consumer, light, overlay, r, g, b, alpha);
        }
    }

    /**
     * Applies the captured walk, head, crouch, and torso-offset pose onto the reusable player model.
     */
    private static void poseModel(PlayerModel<AbstractClientPlayer> model, AfterimageInstance inst) {
        model.head.resetPose();
        model.body.resetPose();
        model.rightArm.resetPose();
        model.leftArm.resetPose();
        model.rightLeg.resetPose();
        model.leftLeg.resetPose();

        model.head.yRot = inst.netHeadYaw * Mth.DEG_TO_RAD;
        model.head.xRot = inst.headPitch * Mth.DEG_TO_RAD;

        model.rightArm.xRot = Mth.cos(inst.walkPos * 0.6662F + (float) Math.PI) * 2.0F * inst.walkSpeed * 0.5F;
        model.leftArm.xRot = Mth.cos(inst.walkPos * 0.6662F) * 2.0F * inst.walkSpeed * 0.5F;
        model.rightLeg.xRot = Mth.cos(inst.walkPos * 0.6662F) * 1.4F * inst.walkSpeed;
        model.leftLeg.xRot = Mth.cos(inst.walkPos * 0.6662F + (float) Math.PI) * 1.4F * inst.walkSpeed;

        if (inst.crouching) {
            model.body.xRot = 0.5F;
            model.rightArm.xRot += 0.4F;
            model.leftArm.xRot += 0.4F;
            model.rightLeg.z = 4.0F;
            model.leftLeg.z = 4.0F;
            model.rightLeg.y = 12.2F;
            model.leftLeg.y = 12.2F;
            model.head.y = 4.2F;
            model.body.y = 3.2F;
            model.leftArm.y = 5.2F;
            model.rightArm.y = 5.2F;
        }

        // Reflect held items, raised arms (eating/bow/shield), and melee swing
        if (inst.rightHandItem) {
            model.rightArm.xRot = model.rightArm.xRot * 0.5F - ((float) Math.PI / 10.0F);
        }
        if (inst.leftHandItem) {
            model.leftArm.xRot = model.leftArm.xRot * 0.5F - ((float) Math.PI / 10.0F);
        }
        if (inst.usingRightHand) {
            model.rightArm.xRot = -1.2F + model.head.xRot * 0.5F;
            model.rightArm.yRot = -0.3F + model.head.yRot * 0.5F;
        }
        if (inst.usingLeftHand) {
            model.leftArm.xRot = -1.2F + model.head.xRot * 0.5F;
            model.leftArm.yRot = 0.3F + model.head.yRot * 0.5F;
        }
        if (inst.attackAnim > 0.0F) {
            float swing = Mth.sin(inst.attackAnim * (float) Math.PI);
            ModelPart swingArm = (inst.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT)
                    ? model.rightArm : model.leftArm;
            swingArm.xRot -= swing * 1.2F;
        }

        // Shift neck and shoulders if the race modifies torso height/width
        PlayerLimbProfile bodyProfile = inst.race.getAppearanceProfile().getPart(PlayerBodyPart.BODY);
        if (bodyProfile.isModified()) {
            float dy = bodyProfile.getLengthDelta();
            float dx = bodyProfile.getWidthDelta() * 0.5F;
            model.body.y -= dy;
            model.head.y -= dy;
            model.rightArm.y -= dy;
            model.leftArm.y -= dy;
            model.rightArm.x -= dx;
            model.leftArm.x += dx;
        }
    }

    /**
     * Lazily bakes and caches the classic or slim vanilla {@link PlayerModel}.
     */
    private static PlayerModel<AbstractClientPlayer> getOrCreateModel(boolean slim) {
        if (slim) {
            if (slimModel == null) {
                slimModel = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            }
            return slimModel;
        } else {
            if (wideModel == null) {
                wideModel = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            }
            return wideModel;
        }
    }
}