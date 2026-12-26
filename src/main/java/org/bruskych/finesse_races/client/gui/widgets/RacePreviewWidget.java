package org.bruskych.finesse_races.client.gui.widgets;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.jetbrains.annotations.NotNull;

import org.bruskych.finesse_races.core.FRConfig;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerAppearanceProfile;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerBodyPart;
import org.bruskych.finesse_races.gameplay.races.appearance.PlayerLimbProfile;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.remedy_core.client.gui.GuiRenderHelper;

/**
 * Interactive Tiled Nine-Slice 3D player preview box for {@code RaceSelectionScreen}.
 * Supports clockwise auto-rotation, Dota-style scroll spin inertia, 360-degree model dragging,
 * Day/Night lighting toggle, 3 selectable poses (Standing / Sitting / Lying), and exact anatomical
 * limb posing with a 3D wireframe hover highlight in native {@link PlayerModel} space.
 */
public class RacePreviewWidget extends AbstractWidget {

    /**
     * Selectable preview poses cycled by the 1/2/3 pose button below the Day/Night toggle.
     */
    public enum PreviewPose {
        STANDING(0),
        SITTING(1),
        LYING(2);

        private final int columnIndex;

        PreviewPose(int columnIndex) {
            this.columnIndex = columnIndex;
        }

        /**
         * Returns the next pose in the cycle (STANDING -> SITTING -> LYING -> STANDING).
         */
        public PreviewPose next() {
            PreviewPose[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }

        /**
         * Returns the texture column index (0, 1, or 2) for this pose button sprite.
         */
        public int getColumnIndex() {
            return this.columnIndex;
        }
    }

    // Active preview instance being rendered right now (read by HumanoidModelMixin)
    private static volatile RacePreviewWidget activePreviewRender;

    // Auto-rotation speed in degrees per second (clockwise)
    private static final float AUTO_ROTATE_DEG_PER_SEC = 28.0F;

    // Pause duration after releasing the mouse before auto-rotation and limb offset reset resume (1 second)
    private static final long RESUME_DELAY_MS = 1000L;

    // Dota-style scroll spin inertia (degrees per second)
    private static final float SCROLL_SPIN_IMPULSE = 220.0F;
    private static final float MAX_SPIN_VELOCITY = 900.0F;
    private static final double SPIN_FRICTION = 2.2D;

    // Tiled Nine-Slice background texture coordinates in background.png (18x18 -> 8px corners, 2px center)
    private static final int BG_U = 238;
    private static final int BG_V = 34;
    private static final int BG_CORNER = 8;
    private static final int BG_CENTER = 2;

    // Corner toggle buttons (12x12 in buttons.png)
    private static final int BTN_SIZE = 12;
    private static final int BTN_MARGIN = 4;
    private static final int BTN_GAP = 2;

    // Day/Night button UVs
    private static final int SUN_U = 0;
    private static final int MOON_U = 12;
    private static final int LIGHT_NORMAL_V = 220;
    private static final int LIGHT_HOVER_V = 232;
    private static final int LIGHT_DISABLED_V = 244;

    // Pose 1/2/3 button UVs (3 columns x 3 rows starting at 24, 220)
    private static final int POSE_BASE_U = 24;
    private static final int POSE_NORMAL_V = 220;
    private static final int POSE_HOVER_V = 232;
    private static final int POSE_DISABLED_V = 244;

    // Hitbox toggle button UVs
    private static final int HITBOX_OFF_U = 60;
    private static final int HITBOX_ON_U = 72;
    private static final int HITBOX_NORMAL_V = 220;
    private static final int HITBOX_HOVER_V = 232;
    private static final int HITBOX_DISABLED_V = 244;

    // Night-mode entity lightmap: dark base skin while emissive *_e.png overlays still shine at FULL_BRIGHT
    private static final int NIGHT_PACKED_LIGHT = LightTexture.pack(1, 0);

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0D);
    private static final Matrix4f IDENTITY_4F = new Matrix4f();

    private enum HitPart {
        NONE, HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG
    }

    private enum DragMode {
        NONE, ROTATE_MODEL, POSE_LIMB
    }

    /**
     * Native {@link PlayerModel} space definition of a body part: joint pivot, rotation angles, and local box (in blocks).
     */
    private record PartGeometry(
            float pivotX, float pivotY, float pivotZ,
            float rotX, float rotY, float rotZ,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ
    ) {
    }

    private final ResourceLocation textureBack;
    private final ResourceLocation textureButtons;
    private final AbstractRace previewRace;

    private float yaw;
    private float pitch;
    private float spinVelocity = 0.0F;

    private boolean nightMode;
    private boolean lightToggleEnabled = true;

    private PreviewPose previewPose;
    private boolean poseToggleEnabled = true;

    private boolean showHitbox;
    private boolean hitboxToggleEnabled = true;

    private DragMode dragMode = DragMode.NONE;
    private HitPart grabbedPart = HitPart.NONE;
    private HitPart hoveredPart = HitPart.NONE;
    private long releaseTimestampMs = 0L;
    private long lastFrameMs = Util.getMillis();

    // User-dragged additive limb pose offsets (radians) applied on top of the active PreviewPose
    private float headXOffset = 0.0F;
    private float headYOffset = 0.0F;
    private float rightArmXOffset = 0.0F;
    private float rightArmZOffset = 0.0F;
    private float leftArmXOffset = 0.0F;
    private float leftArmZOffset = 0.0F;
    private float rightLegXOffset = 0.0F;
    private float rightLegZOffset = 0.0F;
    private float leftLegXOffset = 0.0F;
    private float leftLegZOffset = 0.0F;

    // Cached native PlayerModel-space -> 2D GUI transform matrix from the last rendered frame
    private final Matrix4f lastNativeModelMatrix = new Matrix4f();
    private boolean hasModelMatrix = false;

    /**
     * Creates a new 3D race preview widget snapped to even dimensions for seamless 2px tiled borders.
     */
    public RacePreviewWidget(
            int x, int y, int width, int height,
            ResourceLocation textureBack,
            ResourceLocation textureButtons,
            AbstractRace previewRace,
            float initialYaw, float initialPitch,
            boolean initialNightMode,
            boolean initialShowHitbox,
            PreviewPose initialPose
    ) {
        super(
                x,
                y,
                width - (width % BG_CENTER),
                height - (height % BG_CENTER),
                Component.empty()
        );
        this.textureBack = textureBack;
        this.textureButtons = textureButtons;
        this.previewRace = previewRace;
        this.yaw = initialYaw;
        this.pitch = initialPitch;
        this.nightMode = initialNightMode;
        this.showHitbox = initialShowHitbox;
        this.previewPose = initialPose != null ? initialPose : PreviewPose.STANDING;
    }

    /**
     * Returns whether the 3D F3+B-style race hitbox overlay is currently visible.
     */
    public boolean isShowHitbox() {
        return this.showHitbox;
    }

    /**
     * Enables or disables the Hitbox toggle button.
     */
    public void setHitboxToggleEnabled(boolean enabled) {
        this.hitboxToggleEnabled = enabled;
    }

    /**
     * Returns the preview widget currently rendering its 3D player model, or {@code null} outside preview rendering.
     */
    public static RacePreviewWidget getActivePreviewRender() {
        return activePreviewRender;
    }

    /**
     * Returns the current horizontal rotation angle so it can be preserved across refreshes.
     */
    public float getYaw() {
        return this.yaw;
    }

    /**
     * Returns the current vertical tilt angle so it can be preserved across refreshes.
     */
    public float getPitch() {
        return this.pitch;
    }

    /**
     * Returns whether night lighting mode is currently active.
     */
    public boolean isNightMode() {
        return this.nightMode;
    }

    /**
     * Enables or disables the Day/Night lighting toggle button.
     */
    public void setLightToggleEnabled(boolean enabled) {
        this.lightToggleEnabled = enabled;
    }

    /**
     * Returns the currently selected preview pose (STANDING, SITTING, or LYING).
     */
    public PreviewPose getPreviewPose() {
        return this.previewPose;
    }

    /**
     * Enables or disables the 1/2/3 pose toggle button.
     */
    public void setPoseToggleEnabled(boolean enabled) {
        this.poseToggleEnabled = enabled;
    }

    // -------------------------------------------------------------------------
    // Effective Pose Angles (Base PreviewPose + User Drag Offsets)
    // -------------------------------------------------------------------------

    private float getEffectiveHeadXRot() {
        float base = (this.previewPose == PreviewPose.LYING) ? (-55.0F * DEG_TO_RAD) : 0.0F;
        return Mth.clamp(base + this.headXOffset, -75.0F * DEG_TO_RAD, 55.0F * DEG_TO_RAD);
    }

    private float getEffectiveHeadYRot() {
        return Mth.clamp(this.headYOffset, -75.0F * DEG_TO_RAD, 75.0F * DEG_TO_RAD);
    }

    private float getEffectiveRightArmXRot() {
        float base = switch (this.previewPose) {
            case SITTING -> -36.0F * DEG_TO_RAD;
            case LYING -> -15.0F * DEG_TO_RAD;
            case STANDING -> 0.0F;
        };
        return Mth.clamp(base + this.rightArmXOffset, -170.0F * DEG_TO_RAD, 60.0F * DEG_TO_RAD);
    }

    private float getEffectiveRightArmZRot() {
        return Mth.clamp(this.rightArmZOffset, 0.0F, 145.0F * DEG_TO_RAD);
    }

    private float getEffectiveLeftArmXRot() {
        float base = switch (this.previewPose) {
            case SITTING -> -36.0F * DEG_TO_RAD;
            case LYING -> -15.0F * DEG_TO_RAD;
            case STANDING -> 0.0F;
        };
        return Mth.clamp(base + this.leftArmXOffset, -170.0F * DEG_TO_RAD, 60.0F * DEG_TO_RAD);
    }

    private float getEffectiveLeftArmZRot() {
        return Mth.clamp(this.leftArmZOffset, -145.0F * DEG_TO_RAD, 0.0F);
    }

    private float getEffectiveRightLegXRot() {
        float base = (this.previewPose == PreviewPose.SITTING) ? -1.4137167F : 0.0F;
        return Mth.clamp(base + this.rightLegXOffset, -105.0F * DEG_TO_RAD, 70.0F * DEG_TO_RAD);
    }

    private float getEffectiveRightLegYRot() {
        return (this.previewPose == PreviewPose.SITTING) ? ((float) Math.PI / 10.0F) : 0.0F;
    }

    private float getEffectiveRightLegZRot() {
        float base = (this.previewPose == PreviewPose.SITTING) ? 0.07853982F : 0.0F;
        return Mth.clamp(base + this.rightLegZOffset, 0.0F, 55.0F * DEG_TO_RAD);
    }

    private float getEffectiveLeftLegXRot() {
        float base = (this.previewPose == PreviewPose.SITTING) ? -1.4137167F : 0.0F;
        return Mth.clamp(base + this.leftLegXOffset, -105.0F * DEG_TO_RAD, 70.0F * DEG_TO_RAD);
    }

    private float getEffectiveLeftLegYRot() {
        return (this.previewPose == PreviewPose.SITTING) ? (-(float) Math.PI / 10.0F) : 0.0F;
    }

    private float getEffectiveLeftLegZRot() {
        float base = (this.previewPose == PreviewPose.SITTING) ? -0.07853982F : 0.0F;
        return Mth.clamp(base + this.leftLegZOffset, -55.0F * DEG_TO_RAD, 0.0F);
    }

    /**
     * Applies the active pose (Standing/Sitting/Lying) plus user-dragged limb offsets onto {@link PlayerModel}.
     */
    public void applyCustomLimbPose(PlayerModel<?> model) {
        model.head.xRot = getEffectiveHeadXRot();
        model.head.yRot = getEffectiveHeadYRot();
        model.head.zRot = 0.0F;
        model.hat.copyFrom(model.head);

        model.rightArm.xRot = getEffectiveRightArmXRot();
        model.rightArm.zRot = getEffectiveRightArmZRot();
        model.rightSleeve.copyFrom(model.rightArm);

        model.leftArm.xRot = getEffectiveLeftArmXRot();
        model.leftArm.zRot = getEffectiveLeftArmZRot();
        model.leftSleeve.copyFrom(model.leftArm);

        model.rightLeg.xRot = getEffectiveRightLegXRot();
        model.rightLeg.yRot = getEffectiveRightLegYRot();
        model.rightLeg.zRot = getEffectiveRightLegZRot();
        model.rightPants.copyFrom(model.rightLeg);

        model.leftLeg.xRot = getEffectiveLeftLegXRot();
        model.leftLeg.yRot = getEffectiveLeftLegYRot();
        model.leftLeg.zRot = getEffectiveLeftLegZRot();
        model.leftPants.copyFrom(model.leftLeg);
    }

    // -------------------------------------------------------------------------
    // Rendering
    // -------------------------------------------------------------------------

    /**
     * Draws the Tiled Nine-Slice background, optional night veil, 3D player model, and corner toggle buttons.
     */
    @Override
    protected void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float deltaSec = Math.min(0.1F, (now - this.lastFrameMs) / 1000.0F);
        this.lastFrameMs = now;

        if (this.dragMode == DragMode.NONE) {
            boolean autoActive = (now - this.releaseTimestampMs) >= RESUME_DELAY_MS;
            float baseSpeed = autoActive ? AUTO_ROTATE_DEG_PER_SEC : 0.0F;

            this.yaw = (this.yaw + (baseSpeed + this.spinVelocity) * deltaSec) % 360.0F;

            if (Math.abs(this.spinVelocity) > 0.5F) {
                this.spinVelocity *= (float) Math.exp(-deltaSec * SPIN_FRICTION);
            } else {
                this.spinVelocity = 0.0F;
            }

            if (autoActive) {
                float relax = Math.min(1.0F, deltaSec * 4.5F);
                this.pitch = relaxToZero(this.pitch, relax, 0.05F);
                relaxLimbOffsets(relax);
            }
        }

        int x = this.getX();
        int y = this.getY();
        int w = this.width;
        int h = this.height;

        GuiRenderHelper.renderTiledNineSlice(
                graphics, this.textureBack,
                x, y, w, h,
                BG_U, BG_V,
                BG_CORNER, BG_CENTER
        );

        // Draw night veil BEFORE enableScissor so config inset 0 or 1 is never clipped by the 2px model scissor
        int nightInset = FRConfig.CLIENT.previewNightOverlayInset.get();
        if (this.nightMode && w > nightInset * 2 && h > nightInset * 2) {
            graphics.fill(x + nightInset, y + nightInset, x + w - nightInset, y + h - nightInset, 0x66060814);
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || w < 12 || h < 12) {
            return;
        }

        boolean overLightBtn = isOverCornerButton(mouseX, mouseY, 0);
        boolean overHitboxBtn = isOverCornerButton(mouseX, mouseY, 1);
        boolean overPoseBtn = isOverCornerButton(mouseX, mouseY, 2);

        // Update hovered poseable part (hidden while dragging or hovering over any corner button)
        this.hoveredPart = (this.dragMode == DragMode.NONE && this.isMouseOver(mouseX, mouseY)
                && !overLightBtn && !overHitboxBtn && !overPoseBtn)
                ? pickBodyPart(player, mouseX, mouseY)
                : HitPart.NONE;

        graphics.enableScissor(x + 2, y + 2, x + w - 2, y + h - 2);
        int feetY = y + h - 11;
        renderPreviewPlayer(graphics, player, x + w / 2, feetY, computeModelScale(w, h));
        graphics.disableScissor();

        // Draw buttons in order: 0 = Sun/Moon, 1 = Hitbox, 2 = Pose (1/2/3)
        renderCornerButtons(graphics, overLightBtn, overHitboxBtn, overPoseBtn);
    }

    /**
     * Smoothly relaxes all user-dragged limb offsets back toward the active pose's resting angles.
     */
    private void relaxLimbOffsets(float alpha) {
        this.headXOffset = relaxToZero(this.headXOffset, alpha, 0.005F);
        this.headYOffset = relaxToZero(this.headYOffset, alpha, 0.005F);
        this.rightArmXOffset = relaxToZero(this.rightArmXOffset, alpha, 0.005F);
        this.rightArmZOffset = relaxToZero(this.rightArmZOffset, alpha, 0.005F);
        this.leftArmXOffset = relaxToZero(this.leftArmXOffset, alpha, 0.005F);
        this.leftArmZOffset = relaxToZero(this.leftArmZOffset, alpha, 0.005F);
        this.rightLegXOffset = relaxToZero(this.rightLegXOffset, alpha, 0.005F);
        this.rightLegZOffset = relaxToZero(this.rightLegZOffset, alpha, 0.005F);
        this.leftLegXOffset = relaxToZero(this.leftLegXOffset, alpha, 0.005F);
        this.leftLegZOffset = relaxToZero(this.leftLegZOffset, alpha, 0.005F);
    }

    /**
     * Resets all user-dragged limb offsets immediately (used when switching pose cleanly).
     */
    private void clearLimbOffsets() {
        this.headXOffset = 0.0F;
        this.headYOffset = 0.0F;
        this.rightArmXOffset = 0.0F;
        this.rightArmZOffset = 0.0F;
        this.leftArmXOffset = 0.0F;
        this.leftArmZOffset = 0.0F;
        this.rightLegXOffset = 0.0F;
        this.rightLegZOffset = 0.0F;
        this.leftLegXOffset = 0.0F;
        this.leftLegZOffset = 0.0F;
    }

    /**
     * Lerps a value toward 0 and snaps to 0 once within epsilon.
     */
    private static float relaxToZero(float value, float alpha, float epsilon) {
        return Math.abs(value) > epsilon ? Mth.lerp(alpha, value, 0.0F) : 0.0F;
    }

    /**
     * Computes a responsive model scale based on box dimensions so tall races and their nametags
     * stay proportional across all GUI scales (including narrow Scale 6-7 boxes).
     */
    private int computeModelScale(int boxW, int boxH) {
        float widthBased = (boxW - 8) * 0.62F;
        float heightBased = (boxH - 12) * 0.36F;
        return Math.max(16, Math.min(64, (int) Math.min(widthBased, heightBased)));
    }

    /**
     * Renders the local player completely unequipped with the selected race's appearance, pose, and lighting.
     */
    @SuppressWarnings("deprecation")
    private void renderPreviewPlayer(GuiGraphics graphics, LocalPlayer player, int centerX, int feetY, int scale) {
        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(centerX, feetY, 80.0D);
        poseStack.mulPoseMatrix(new Matrix4f().scaling((float) scale, (float) scale, (float) (-scale)));

        Quaternionf baseFlip = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf pitchQuat = new Quaternionf().rotateX(this.pitch * DEG_TO_RAD);
        Quaternionf yawQuat = new Quaternionf().rotateY(this.yaw * DEG_TO_RAD);

        // Pivot rotation around waist when standing, lower when sitting/lying so the model stays centered
        double pivotHeight = switch (this.previewPose) {
            case STANDING -> 0.90D;
            case SITTING -> 0.62D;
            case LYING -> 0.30D;
        };

        poseStack.mulPose(baseFlip);
        poseStack.translate(0.0D, pivotHeight, 0.0D);
        poseStack.mulPose(pitchQuat);
        poseStack.mulPose(yawQuat);
        poseStack.translate(0.0D, -pivotHeight, 0.0D);

        // Draw nametag in upright rotated space before applying lying-down body tilt
        renderPreviewNametag(poseStack, graphics, player, yawQuat, pitchQuat);

        // Save upright rotated matrix (before prone tilt) so the axis-aligned hitbox stays vertical on the floor
        Matrix4f uprightHitboxPose = new Matrix4f(poseStack.last().pose());

        // Apply whole-body placement transform for SITTING (ground hips) or LYING (prone flat on ground)
        applyWholeBodyPoseTransform(poseStack);

        // Cache exact native PlayerModel-space transform (matches LivingEntityRenderer + PlayerRendererMixin)
        this.lastNativeModelMatrix.set(poseStack.last().pose());
        applyNativePlayerModelSpace(this.lastNativeModelMatrix);
        this.hasModelMatrix = true;

        float prevBodyRot = player.yBodyRot;
        float prevYRot = player.getYRot();
        float prevXRot = player.getXRot();
        float prevHeadRotO = player.yHeadRotO;
        float prevHeadRot = player.yHeadRot;

        player.yBodyRot = 180.0F;
        player.setYRot(180.0F);
        player.setXRot(0.0F);
        player.yHeadRot = 180.0F;
        player.yHeadRotO = 180.0F;

        Inventory inv = player.getInventory();
        int selectedSlot = inv.selected;
        ItemStack prevMain = inv.items.get(selectedSlot);
        ItemStack prevOff = inv.offhand.get(0);
        ItemStack prevFeet = inv.armor.get(0);
        ItemStack prevLegs = inv.armor.get(1);
        ItemStack prevChest = inv.armor.get(2);
        ItemStack prevHead = inv.armor.get(3);

        inv.items.set(selectedSlot, ItemStack.EMPTY);
        inv.offhand.set(0, ItemStack.EMPTY);
        inv.armor.set(0, ItemStack.EMPTY);
        inv.armor.set(1, ItemStack.EMPTY);
        inv.armor.set(2, ItemStack.EMPTY);
        inv.armor.set(3, ItemStack.EMPTY);

        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        Quaternionf cameraOrient = new Quaternionf(pitchQuat).conjugate();
        dispatcher.overrideCameraOrientation(cameraOrient);
        dispatcher.setRenderShadow(false);

        try {
            activePreviewRender = this;
            RaceManager.setClientPreviewRace(player.getUUID(), this.previewRace);
            int entityLight = this.nightMode ? NIGHT_PACKED_LIGHT : LightTexture.FULL_BRIGHT;
            RenderSystem.runAsFancy(() ->
                    dispatcher.render(player, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F, poseStack, graphics.bufferSource(), entityLight)
            );
            renderHoveredPartOutline(poseStack, graphics, player);
            if (this.showHitbox) {
                renderPreviewHitbox(uprightHitboxPose, graphics);
            }
            graphics.flush();
        } finally {
            activePreviewRender = null;
            RaceManager.clearClientPreviewRace();
            dispatcher.setRenderShadow(true);

            inv.items.set(selectedSlot, prevMain);
            inv.offhand.set(0, prevOff);
            inv.armor.set(0, prevFeet);
            inv.armor.set(1, prevLegs);
            inv.armor.set(2, prevChest);
            inv.armor.set(3, prevHead);

            player.yBodyRot = prevBodyRot;
            player.setYRot(prevYRot);
            player.setXRot(prevXRot);
            player.yHeadRotO = prevHeadRotO;
            player.yHeadRot = prevHeadRot;

            poseStack.popPose();
            Lighting.setupFor3DItems();
        }
    }

    /**
     * Renders the race's true 3D hitbox (matching F3+B: outer bounding box + red eye-height band)
     * adapted for Standing, Sitting, Lying poses and future dynamic head-pitch hitboxes (e.g., Demon horns).
     */
    private void renderPreviewHitbox(Matrix4f uprightPose, GuiGraphics graphics) {
        Pose mcPose = (this.previewPose == PreviewPose.LYING) ? Pose.SWIMMING : Pose.STANDING;
        boolean seated = (this.previewPose == PreviewPose.SITTING);

        EntityDimensions dims = (this.previewRace != null)
                ? this.previewRace.getDynamicDimensions(mcPose, seated, getEffectiveHeadXRot())
                : (mcPose == Pose.SWIMMING ? EntityDimensions.scalable(0.6F, 0.6F) : EntityDimensions.scalable(0.6F, 1.8F));

        float halfW = dims.width * 0.5F;
        float height = dims.height;
        float eyeY;

        if (seated) {
            // Match the seated preview grounding offset (thighs resting on Y = 0)
            float vanillaSeatDrop = 10.0F * (0.9375F / 16.0F);
            height = Math.max(0.35F, dims.height - vanillaSeatDrop);
            float baseEye = (this.previewRace != null) ? this.previewRace.getSeatedEyeHeight() : 1.62F;
            eyeY = Mth.clamp(baseEye - vanillaSeatDrop, 0.10F, height - 0.05F);
        } else if (mcPose == Pose.SWIMMING) {
            float vanillaEye = 0.40F;
            eyeY = (this.previewRace != null)
                    ? this.previewRace.getDimensionsProfile().applyEyeHeight(Pose.SWIMMING, vanillaEye)
                    : vanillaEye;
            eyeY = Mth.clamp(eyeY, 0.08F, height - 0.04F);
        } else {
            float vanillaEye = 1.62F;
            eyeY = (this.previewRace != null)
                    ? this.previewRace.getDimensionsProfile().applyEyeHeight(Pose.STANDING, vanillaEye)
                    : vanillaEye;
            eyeY = Mth.clamp(eyeY, 0.10F, height - 0.05F);
        }

        VertexConsumer consumer = graphics.bufferSource().getBuffer(RenderType.gui());

        // Outer F3+B hitbox wireframe (solid front edges, dashed back edges)
        drawWireframeBoxWithBackDashes(
                uprightPose, consumer, this.nightMode,
                -halfW, 0.0F, -halfW,
                halfW, height, halfW
        );

        // Vanilla F3+B red eye-level ring around the hitbox perimeter
        float eyeAlpha = this.nightMode ? 0.78F : 0.90F;
        emitLineSegment(consumer, uprightPose, -halfW, eyeY, -halfW,  halfW, eyeY, -halfW, 162.0F, true, 1.0F, 0.18F, 0.18F, eyeAlpha);
        emitLineSegment(consumer, uprightPose,  halfW, eyeY, -halfW,  halfW, eyeY,  halfW, 162.0F, true, 1.0F, 0.18F, 0.18F, eyeAlpha);
        emitLineSegment(consumer, uprightPose,  halfW, eyeY,  halfW, -halfW, eyeY,  halfW, 162.0F, true, 1.0F, 0.18F, 0.18F, eyeAlpha);
        emitLineSegment(consumer, uprightPose, -halfW, eyeY,  halfW, -halfW, eyeY, -halfW, 162.0F, true, 1.0F, 0.18F, 0.18F, eyeAlpha);
    }

    /**
     * Positions the whole player body flush on the preview floor for SITTING and LYING poses.
     */
    private void applyWholeBodyPoseTransform(PoseStack poseStack) {
        if (this.previewPose == PreviewPose.SITTING) {
            // Lower hips onto the preview floor so thighs rest cleanly on the ground line
            poseStack.translate(0.0D, -computeSeatDropBlocks(), 0.0D);
        } else if (this.previewPose == PreviewPose.LYING) {
            // Lay flat face-down (vanilla prone/crawling pose) centered horizontally on the floor
            float halfBodyLen = computeStandingHeadTopY() * 0.5F;
            poseStack.translate(0.0D, 0.14D, halfBodyLen);
            poseStack.mulPose(new Quaternionf().rotateX(-90.0F * DEG_TO_RAD));
        }
    }

    /**
     * Computes how many blocks to lower the player in SITTING pose so the seated thighs touch the floor.
     */
    private float computeSeatDropBlocks() {
        float legDelta = 0.0F;
        if (this.previewRace != null && this.previewRace.getAppearanceProfile() != null) {
            legDelta = this.previewRace.getAppearanceProfile().getVerticalOffsetPixels();
        }
        // Vanilla leg is 12px and thigh half-depth is ~2px -> drop (10 + legDelta) model pixels
        return Math.max(0.0F, (10.0F + legDelta) * (0.9375F / 16.0F));
    }

    /**
     * Computes the standing top-of-head visual height in blocks for the preview race.
     */
    private float computeStandingHeadTopY() {
        float extraPixels = 0.0F;
        if (this.previewRace != null && this.previewRace.getAppearanceProfile() != null) {
            PlayerAppearanceProfile profile = this.previewRace.getAppearanceProfile();
            extraPixels = profile.getVerticalOffsetPixels()
                    + profile.getPart(PlayerBodyPart.BODY).getLengthDelta()
                    + profile.getPart(PlayerBodyPart.HEAD).getLengthDelta();
        }
        return (32.0F + extraPixels) * (0.9375F / 16.0F);
    }

    /**
     * Applies the exact same 4 transforms that {@code LivingEntityRenderer#render}, {@code PlayerRenderer#scale},
     * and {@code PlayerRendererMixin} apply before calling {@code ModelPart#translateAndRotate}.
     */
    private void applyNativePlayerModelSpace(Matrix4f mat) {
        float verticalOffsetPx = 0.0F;
        if (this.previewRace != null && this.previewRace.getAppearanceProfile() != null) {
            verticalOffsetPx = this.previewRace.getAppearanceProfile().getVerticalOffsetPixels();
        }
        mat.scale(-1.0F, -1.0F, 1.0F);
        mat.scale(0.9375F, 0.9375F, 0.9375F);
        mat.translate(0.0F, -verticalOffsetPx / 16.0F, 0.0F);
        mat.translate(0.0F, -1.501F, 0.0F);
    }

    /**
     * Applies exact {@code ModelPart#translateAndRotate} transforms onto a {@link Matrix4f}.
     */
    private static void applyPartTransform(Matrix4f mat, PartGeometry g) {
        mat.translate(g.pivotX(), g.pivotY(), g.pivotZ());
        if (g.rotZ() != 0.0F) mat.rotateZ(g.rotZ());
        if (g.rotY() != 0.0F) mat.rotateY(g.rotY());
        if (g.rotX() != 0.0F) mat.rotateX(g.rotX());
    }

    /**
     * Builds the exact native {@link PlayerModel} pivot, rotation, and local bounding box for a body part,
     * matching vanilla {@code PlayerModel}, slim/classic arms, and {@code PlayerAppearanceProfile} deltas.
     */
    private PartGeometry getPartGeometry(LocalPlayer player, HitPart part) {
        boolean slim = player != null && "slim".equals(player.getModelName());
        float baseArmW = slim ? 3.0F : 4.0F;
        float baseArmY = slim ? 2.5F : 2.0F;

        float bodyHDelta = 0.0F, bodyWDelta = 0.0F, bodyDDelta = 0.0F;
        float headHDelta = 0.0F, headWDelta = 0.0F, headDDelta = 0.0F;
        float rArmHDelta = 0.0F, rArmWDelta = 0.0F, rArmDDelta = 0.0F;
        float lArmHDelta = 0.0F, lArmWDelta = 0.0F, lArmDDelta = 0.0F;
        float rLegHDelta = 0.0F, rLegWDelta = 0.0F, rLegDDelta = 0.0F;
        float lLegHDelta = 0.0F, lLegWDelta = 0.0F, lLegDDelta = 0.0F;

        if (this.previewRace != null && this.previewRace.getAppearanceProfile() != null) {
            PlayerAppearanceProfile p = this.previewRace.getAppearanceProfile();
            PlayerLimbProfile body = p.getPart(PlayerBodyPart.BODY);
            PlayerLimbProfile head = p.getPart(PlayerBodyPart.HEAD);
            PlayerLimbProfile rArm = p.getPart(PlayerBodyPart.RIGHT_ARM);
            PlayerLimbProfile lArm = p.getPart(PlayerBodyPart.LEFT_ARM);
            PlayerLimbProfile rLeg = p.getPart(PlayerBodyPart.RIGHT_LEG);
            PlayerLimbProfile lLeg = p.getPart(PlayerBodyPart.LEFT_LEG);

            bodyHDelta = body.getLengthDelta(); bodyWDelta = body.getWidthDelta(); bodyDDelta = body.getDepthDelta();
            headHDelta = head.getLengthDelta(); headWDelta = head.getWidthDelta(); headDDelta = head.getDepthDelta();
            rArmHDelta = rArm.getLengthDelta(); rArmWDelta = rArm.getWidthDelta(); rArmDDelta = rArm.getDepthDelta();
            lArmHDelta = lArm.getLengthDelta(); lArmWDelta = lArm.getWidthDelta(); lArmDDelta = lArm.getDepthDelta();
            rLegHDelta = rLeg.getLengthDelta(); rLegWDelta = rLeg.getWidthDelta(); rLegDDelta = rLeg.getDepthDelta();
            lLegHDelta = lLeg.getLengthDelta(); lLegWDelta = lLeg.getWidthDelta(); lLegDDelta = lLeg.getDepthDelta();
        }

        final float s = 1.0F / 16.0F;
        return switch (part) {
            case HEAD -> new PartGeometry(
                    0.0F, -bodyHDelta * s, 0.0F,
                    getEffectiveHeadXRot(), getEffectiveHeadYRot(), 0.0F,
                    (-4.0F - headWDelta * 0.5F) * s, (-8.0F - headHDelta) * s, (-4.0F - headDDelta * 0.5F) * s,
                    ( 4.0F + headWDelta * 0.5F) * s,  0.0F,                    ( 4.0F + headDDelta * 0.5F) * s
            );
            case BODY -> new PartGeometry(
                    0.0F, -bodyHDelta * s, 0.0F,
                    0.0F, 0.0F, 0.0F,
                    (-4.0F - bodyWDelta * 0.5F) * s,  0.0F,                   (-2.0F - bodyDDelta * 0.5F) * s,
                    ( 4.0F + bodyWDelta * 0.5F) * s, (12.0F + bodyHDelta) * s, ( 2.0F + bodyDDelta * 0.5F) * s
            );
            case RIGHT_ARM -> new PartGeometry(
                    (-5.0F - bodyWDelta * 0.5F) * s, (baseArmY - bodyHDelta) * s, 0.0F,
                    getEffectiveRightArmXRot(), 0.0F, getEffectiveRightArmZRot(),
                    (-(baseArmW - 1.0F) - rArmWDelta * 0.5F) * s, -2.0F * s,                (-2.0F - rArmDDelta * 0.5F) * s,
                    ( 1.0F + rArmWDelta * 0.5F) * s,              (10.0F + rArmHDelta) * s, ( 2.0F + rArmDDelta * 0.5F) * s
            );
            case LEFT_ARM -> new PartGeometry(
                    ( 5.0F + bodyWDelta * 0.5F) * s, (baseArmY - bodyHDelta) * s, 0.0F,
                    getEffectiveLeftArmXRot(), 0.0F, getEffectiveLeftArmZRot(),
                    (-1.0F - lArmWDelta * 0.5F) * s,              -2.0F * s,                (-2.0F - lArmDDelta * 0.5F) * s,
                    ((baseArmW - 1.0F) + lArmWDelta * 0.5F) * s,  (10.0F + lArmHDelta) * s, ( 2.0F + lArmDDelta * 0.5F) * s
            );
            case RIGHT_LEG -> new PartGeometry(
                    -1.9F * s, 12.0F * s, 0.0F,
                    getEffectiveRightLegXRot(), getEffectiveRightLegYRot(), getEffectiveRightLegZRot(),
                    (-2.0F - rLegWDelta * 0.5F) * s, 0.0F,                   (-2.0F - rLegDDelta * 0.5F) * s,
                    ( 2.0F + rLegWDelta * 0.5F) * s, (12.0F + rLegHDelta) * s, ( 2.0F + rLegDDelta * 0.5F) * s
            );
            case LEFT_LEG -> new PartGeometry(
                    1.9F * s, 12.0F * s, 0.0F,
                    getEffectiveLeftLegXRot(), getEffectiveLeftLegYRot(), getEffectiveLeftLegZRot(),
                    (-2.0F - lLegWDelta * 0.5F) * s, 0.0F,                   (-2.0F - lLegDDelta * 0.5F) * s,
                    ( 2.0F + lLegWDelta * 0.5F) * s, (12.0F + lLegHDelta) * s, ( 2.0F + lLegDDelta * 0.5F) * s
            );
            default -> null;
        };
    }

    /**
     * Draws a pixel-accurate 3D wireframe outline around the hovered limb in native {@link PlayerModel} space.
     */
    private void renderHoveredPartOutline(PoseStack poseStack, GuiGraphics graphics, LocalPlayer player) {
        if (this.hoveredPart == HitPart.NONE || this.hoveredPart == HitPart.BODY) {
            return;
        }
        PartGeometry g = getPartGeometry(player, this.hoveredPart);
        if (g == null) {
            return;
        }

        Matrix4f partPose = new Matrix4f(poseStack.last().pose());
        applyNativePlayerModelSpace(partPose);
        applyPartTransform(partPose, g);

        float pad = (this.hoveredPart == HitPart.HEAD) ? 0.036F : 0.020F;
        VertexConsumer consumer = graphics.bufferSource().getBuffer(RenderType.gui());

        drawWireframeBoxWithBackDashes(
                partPose, consumer, this.nightMode,
                g.minX() - pad, g.minY() - pad, g.minZ() - pad,
                g.maxX() + pad, g.maxY() + pad, g.maxZ() + pad
        );
    }

    /**
     * Draws a 3D box wireframe using custom 2D GUI quads:
     * back/occluded edges render as soft dashes (z = 160), and front edges render as crisp solid lines (z = 161).
     */
    private static void drawWireframeBoxWithBackDashes(
            Matrix4f pose,
            VertexConsumer consumer,
            boolean nightMode,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ
    ) {
        float midX = (minX + maxX) * 0.5F;
        float midY = (minY + maxY) * 0.5F;
        float midZ = (minZ + maxZ) * 0.5F;

        Vector4f tmp = new Vector4f();
        float centerZ = tmp.set(midX, midY, midZ, 1.0F).mul(pose).z;

        boolean[] front = new boolean[6];
        front[0] = tmp.set(minX, midY, midZ, 1.0F).mul(pose).z > centerZ;
        front[1] = tmp.set(maxX, midY, midZ, 1.0F).mul(pose).z > centerZ;
        front[2] = tmp.set(midX, minY, midZ, 1.0F).mul(pose).z > centerZ;
        front[3] = tmp.set(midX, maxY, midZ, 1.0F).mul(pose).z > centerZ;
        front[4] = tmp.set(midX, midY, minZ, 1.0F).mul(pose).z > centerZ;
        front[5] = tmp.set(midX, midY, maxZ, 1.0F).mul(pose).z > centerZ;

        float[][] c = {
                { minX, minY, minZ }, { maxX, minY, minZ },
                { maxX, maxY, minZ }, { minX, maxY, minZ },
                { minX, minY, maxZ }, { maxX, minY, maxZ },
                { maxX, maxY, maxZ }, { minX, maxY, maxZ }
        };

        int[][] edges = {
                { 0, 1, 2, 4 }, { 1, 2, 1, 4 }, { 2, 3, 3, 4 }, { 3, 0, 0, 4 },
                { 4, 5, 2, 5 }, { 5, 6, 1, 5 }, { 6, 7, 3, 5 }, { 7, 4, 0, 5 },
                { 0, 4, 0, 2 }, { 1, 5, 1, 2 }, { 2, 6, 1, 3 }, { 3, 7, 0, 3 }
        };

        float lineR = nightMode ? 0.55F : 1.0F;
        float lineG = nightMode ? 0.58F : 1.0F;
        float lineB = nightMode ? 0.62F : 1.0F;
        float frontAlpha = nightMode ? 0.80F : 0.92F;
        float backAlpha = nightMode ? 0.28F : 0.35F;

        for (int[] e : edges) {
            boolean isFrontEdge = front[e[2]] || front[e[3]];
            if (!isFrontEdge) {
                float[] p0 = c[e[0]];
                float[] p1 = c[e[1]];
                drawDashedEdge(consumer, pose, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], 7, 160.0F, lineR, lineG, lineB, backAlpha);
            }
        }

        for (int[] e : edges) {
            boolean isFrontEdge = front[e[2]] || front[e[3]];
            if (isFrontEdge) {
                float[] p0 = c[e[0]];
                float[] p1 = c[e[1]];
                emitLineSegment(consumer, pose, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], 161.0F, true, lineR, lineG, lineB, frontAlpha);
            }
        }
    }

    /**
     * Subdivides a 3D edge into alternating visible dashes and gaps.
     */
    private static void drawDashedEdge(
            VertexConsumer consumer, Matrix4f pose,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int segments, float guiZ, float r, float g, float b, float a
    ) {
        for (int i = 0; i < segments; i += 2) {
            float t0 = (float) i / segments;
            float t1 = (float) Math.min(i + 1, segments) / segments;
            emitLineSegment(
                    consumer, pose,
                    Mth.lerp(t0, x0, x1), Mth.lerp(t0, y0, y1), Mth.lerp(t0, z0, z1),
                    Mth.lerp(t1, x0, x1), Mth.lerp(t1, y0, y1), Mth.lerp(t1, z0, z1),
                    guiZ, false, r, g, b, a
            );
        }
    }

    /**
     * Emits a 100% symmetric, front-facing 2D GUI quad for a 3D wireframe edge via {@link RenderType#gui()}.
     */
    private static void emitLineSegment(
            VertexConsumer consumer, Matrix4f pose,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float guiZ, boolean extendCaps, float r, float g, float b, float a
    ) {
        Vector4f s0 = new Vector4f(x0, y0, z0, 1.0F).mul(pose);
        Vector4f s1 = new Vector4f(x1, y1, z1, 1.0F).mul(pose);

        float dx = s1.x - s0.x;
        float dy = s1.y - s0.y;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1.0E-4F) {
            return;
        }

        float ux = dx / len;
        float uy = dy / len;
        float halfW = 0.45F;

        float ax = extendCaps ? s0.x - ux * halfW : s0.x;
        float ay = extendCaps ? s0.y - uy * halfW : s0.y;
        float bx = extendCaps ? s1.x + ux * halfW : s1.x;
        float by = extendCaps ? s1.y + uy * halfW : s1.y;

        float px = -uy * halfW;
        float py = ux * halfW;

        consumer.vertex(IDENTITY_4F, ax + px, ay + py, guiZ).color(r, g, b, a).endVertex();
        consumer.vertex(IDENTITY_4F, bx + px, by + py, guiZ).color(r, g, b, a).endVertex();
        consumer.vertex(IDENTITY_4F, bx - px, by - py, guiZ).color(r, g, b, a).endVertex();
        consumer.vertex(IDENTITY_4F, ax - px, ay - py, guiZ).color(r, g, b, a).endVertex();
    }

    /**
     * Renders the player's plain white nametag attached directly above the head for Standing, Sitting, and Lying poses.
     */
    private void renderPreviewNametag(
            PoseStack poseStack,
            GuiGraphics graphics,
            LocalPlayer player,
            Quaternionf yawQuat,
            Quaternionf pitchQuat
    ) {
        float headTopY = computeStandingHeadTopY();
        double tagY;
        double tagZ;

        switch (this.previewPose) {
            case SITTING -> {
                tagY = Math.max(0.85D, headTopY - computeSeatDropBlocks()) + 0.34D;
                tagZ = 0.0D;
            }
            case LYING -> {
                // Directly above the prone player's lifted head near the front of the lying body
                tagY = 0.80D;
                tagZ = -(headTopY * 0.5D) + 0.22D;
            }
            default -> {
                tagY = headTopY + 0.34D;
                tagZ = 0.0D;
            }
        }

        poseStack.pushPose();
        poseStack.translate(0.0D, tagY, tagZ);
        poseStack.mulPose(new Quaternionf(yawQuat).conjugate());
        poseStack.mulPose(new Quaternionf(pitchQuat).conjugate());
        poseStack.scale(-0.019F, -0.019F, 0.019F);

        Font font = Minecraft.getInstance().font;
        Component name = player.getDisplayName();
        float halfWidth = -font.width(name) / 2.0F;
        Matrix4f matrix = poseStack.last().pose();

        font.drawInBatch(
                name, halfWidth, 0.0F, 0xFFFFFFFF, false,
                matrix, graphics.bufferSource(),
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT
        );
        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // Corner Toggle Buttons (Day/Night + HitBox + Pose 1/2/3)
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if the cursor is over the stacked corner button at {@code slotIndex}
     * (0 = Sun/Moon, 1 = Hitbox, 2 = Pose 1/2/3).
     */
    private boolean isOverCornerButton(double mouseX, double mouseY, int slotIndex) {
        int btnX = this.getX() + this.width - BTN_SIZE - BTN_MARGIN;
        int btnY = this.getY() + BTN_MARGIN + slotIndex * (BTN_SIZE + BTN_GAP);
        return mouseX >= btnX && mouseX < btnX + BTN_SIZE
                && mouseY >= btnY && mouseY < btnY + BTN_SIZE;
    }

    /**
     * Renders the 3 stacked 12x12 buttons in the top-right corner:
     * 0 = Sun/Moon, 1 = Hitbox, 2 = Pose (1/2/3).
     */
    private void renderCornerButtons(GuiGraphics graphics, boolean overLight, boolean overHitbox, boolean overPose) {
        int btnX = this.getX() + this.width - BTN_SIZE - BTN_MARGIN;
        int lightY = this.getY() + BTN_MARGIN;
        int hitboxY = lightY + (BTN_SIZE + BTN_GAP);
        int poseY = hitboxY + (BTN_SIZE + BTN_GAP);

        int lightU = this.nightMode ? MOON_U : SUN_U;
        int lightV = !this.lightToggleEnabled ? LIGHT_DISABLED_V : (overLight ? LIGHT_HOVER_V : LIGHT_NORMAL_V);

        int hitboxU = this.showHitbox ? HITBOX_ON_U : HITBOX_OFF_U;
        int hitboxV = !this.hitboxToggleEnabled ? HITBOX_DISABLED_V : (overHitbox ? HITBOX_HOVER_V : HITBOX_NORMAL_V);

        int poseU = POSE_BASE_U + (this.previewPose.getColumnIndex() * BTN_SIZE);
        int poseV = !this.poseToggleEnabled ? POSE_DISABLED_V : (overPose ? POSE_HOVER_V : POSE_NORMAL_V);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, 200.0D);
        graphics.blit(this.textureButtons, btnX, lightY, lightU, lightV, BTN_SIZE, BTN_SIZE, 256, 256);
        graphics.blit(this.textureButtons, btnX, hitboxY, hitboxU, hitboxV, BTN_SIZE, BTN_SIZE, 256, 256);
        graphics.blit(this.textureButtons, btnX, poseY, poseU, poseV, BTN_SIZE, BTN_SIZE, 256, 256);
        poseStack.popPose();
    }

    // -------------------------------------------------------------------------
    // 3D Hit-Testing & Input
    // -------------------------------------------------------------------------

    /**
     * Determines which of the 6 player body parts is closest to the camera under the mouse cursor.
     */
    private HitPart pickBodyPart(LocalPlayer player, double mouseX, double mouseY) {
        if (!this.hasModelMatrix) {
            return HitPart.NONE;
        }

        HitPart bestPart = HitPart.NONE;
        float bestDepth = -Float.MAX_VALUE;
        Matrix4f partMatrix = new Matrix4f();

        for (HitPart part : new HitPart[]{
                HitPart.HEAD, HitPart.RIGHT_ARM, HitPart.LEFT_ARM,
                HitPart.RIGHT_LEG, HitPart.LEFT_LEG, HitPart.BODY
        }) {
            PartGeometry g = getPartGeometry(player, part);
            if (g == null) continue;

            partMatrix.set(this.lastNativeModelMatrix);
            applyPartTransform(partMatrix, g);

            float depth = testBox(part, partMatrix, g.minX(), g.minY(), g.minZ(), g.maxX(), g.maxY(), g.maxZ(), mouseX, mouseY, bestDepth);
            if (depth > bestDepth) {
                bestDepth = depth;
                bestPart = part;
            }
        }

        return bestPart;
    }

    private float testBox(
            HitPart part,
            Matrix4f matrix,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            double mouseX, double mouseY,
            float currentBest
    ) {
        float minSX = Float.MAX_VALUE;
        float maxSX = -Float.MAX_VALUE;
        float minSY = Float.MAX_VALUE;
        float maxSY = -Float.MAX_VALUE;
        float maxSZ = -Float.MAX_VALUE;

        Vector4f v = new Vector4f();
        for (int i = 0; i < 8; i++) {
            float cx = (i & 1) == 0 ? minX : maxX;
            float cy = (i & 2) == 0 ? minY : maxY;
            float cz = (i & 4) == 0 ? minZ : maxZ;
            v.set(cx, cy, cz, 1.0F).mul(matrix);

            if (v.x < minSX) minSX = v.x;
            if (v.x > maxSX) maxSX = v.x;
            if (v.y < minSY) minSY = v.y;
            if (v.y > maxSY) maxSY = v.y;
            if (v.z > maxSZ) maxSZ = v.z;
        }

        float pad = (part == HitPart.BODY) ? 0.0F : 2.0F;
        if (mouseX >= minSX - pad && mouseX <= maxSX + pad && mouseY >= minSY - pad && mouseY <= maxSY + pad) {
            return Math.max(currentBest, maxSZ);
        }
        return currentBest;
    }

    /**
     * Handles corner button clicks, limb grabbing for posing, or whole-model grabbing for rotation.
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.isMouseOver(mouseX, mouseY) || button != 0) {
            return false;
        }

        if (isOverCornerButton(mouseX, mouseY, 0)) {
            if (this.lightToggleEnabled) {
                this.nightMode = !this.nightMode;
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
                );
            }
            return true;
        }

        if (isOverCornerButton(mouseX, mouseY, 1)) {
            if (this.hitboxToggleEnabled) {
                this.showHitbox = !this.showHitbox;
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
                );
            }
            return true;
        }

        if (isOverCornerButton(mouseX, mouseY, 2)) {
            if (this.poseToggleEnabled) {
                this.previewPose = this.previewPose.next();
                clearLimbOffsets();
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
                );
            }
            return true;
        }

        this.spinVelocity = 0.0F;
        HitPart hit = pickBodyPart(Minecraft.getInstance().player, mouseX, mouseY);

        if (hit == HitPart.BODY || hit == HitPart.NONE) {
            this.dragMode = DragMode.ROTATE_MODEL;
            this.grabbedPart = HitPart.NONE;
        } else {
            this.dragMode = DragMode.POSE_LIMB;
            this.grabbedPart = hit;
        }
        return true;
    }

    /**
     * Either rotates the whole 3D model or poses the grabbed limb additively on top of the active pose.
     */
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || this.dragMode == DragMode.NONE) {
            return false;
        }

        if (this.dragMode == DragMode.ROTATE_MODEL) {
            this.yaw = (this.yaw + (float) dragX * 1.4F) % 360.0F;
            this.pitch = Mth.clamp(this.pitch - (float) dragY * 1.1F, -70.0F, 70.0F);
            return true;
        }

        float dx = (float) dragX * 0.032F;
        float dy = (float) dragY * 0.032F;
        float facingSign = Mth.cos(this.yaw * DEG_TO_RAD) >= 0.0F ? 1.0F : -1.0F;

        switch (this.grabbedPart) {
            case HEAD -> {
                this.headYOffset = Mth.clamp(this.headYOffset - dx * facingSign, -75.0F * DEG_TO_RAD, 75.0F * DEG_TO_RAD);
                this.headXOffset = Mth.clamp(this.headXOffset + dy, -70.0F * DEG_TO_RAD, 70.0F * DEG_TO_RAD);
            }
            case RIGHT_ARM -> {
                this.rightArmXOffset = Mth.clamp(this.rightArmXOffset + dy, -170.0F * DEG_TO_RAD, 90.0F * DEG_TO_RAD);
                this.rightArmZOffset = Mth.clamp(this.rightArmZOffset - dx * facingSign, 0.0F, 145.0F * DEG_TO_RAD);
            }
            case LEFT_ARM -> {
                this.leftArmXOffset = Mth.clamp(this.leftArmXOffset + dy, -170.0F * DEG_TO_RAD, 90.0F * DEG_TO_RAD);
                this.leftArmZOffset = Mth.clamp(this.leftArmZOffset - dx * facingSign, -145.0F * DEG_TO_RAD, 0.0F);
            }
            case RIGHT_LEG -> {
                this.rightLegXOffset = Mth.clamp(this.rightLegXOffset + dy, -105.0F * DEG_TO_RAD, 110.0F * DEG_TO_RAD);
                this.rightLegZOffset = Mth.clamp(this.rightLegZOffset - dx * facingSign, 0.0F, 55.0F * DEG_TO_RAD);
            }
            case LEFT_LEG -> {
                this.leftLegXOffset = Mth.clamp(this.leftLegXOffset + dy, -105.0F * DEG_TO_RAD, 110.0F * DEG_TO_RAD);
                this.leftLegZOffset = Mth.clamp(this.leftLegZOffset - dx * facingSign, -55.0F * DEG_TO_RAD, 0.0F);
            }
            default -> {
            }
        }
        return true;
    }

    /**
     * Releases manual dragging/posing and starts the 1-second pause before smoothly resuming auto-rotation.
     */
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.dragMode != DragMode.NONE && button == 0) {
            this.dragMode = DragMode.NONE;
            this.grabbedPart = HitPart.NONE;
            this.releaseTimestampMs = Util.getMillis();
            return true;
        }
        return false;
    }

    /**
     * Adds smooth Dota-style rotational inertia when scrolling over the 3D preview.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!this.isMouseOver(mouseX, mouseY) || delta == 0.0D) {
            return false;
        }
        float impulse = (float) (-Math.signum(delta)) * SCROLL_SPIN_IMPULSE;
        this.spinVelocity = Mth.clamp(this.spinVelocity + impulse, -MAX_SPIN_VELOCITY, MAX_SPIN_VELOCITY);
        return true;
    }

    /**
     * Narration stub for accessibility.
     */
    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}