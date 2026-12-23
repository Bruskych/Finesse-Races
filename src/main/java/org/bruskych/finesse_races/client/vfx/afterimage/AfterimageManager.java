package org.bruskych.finesse_races.client.vfx.afterimage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.client.render.player.RaceSkinResolver;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.vfx.AfterimageConfig;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Manages active client-side {@link AfterimageInstance} silhouettes,
 * enforcing a hard cap and distance culling to protect client FPS.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AfterimageManager {

    private static final int MAX_ACTIVE_AFTERIMAGES = 30;
    private static final double MAX_SPAWN_DISTANCE_SQR = 48.0D * 48.0D;

    private static final List<AfterimageInstance> ACTIVE = new ArrayList<>();

    /**
     * Prevents instantiation of this client manager.
     */
    private AfterimageManager() {
    }

    /**
     * Captures a new afterimage snapshot from the given player and adds it to the active list.
     */
    public static void spawnFromPlayer(
            AbstractClientPlayer player,
            AbstractRace race,
            AfterimageConfig config,
            double x, double y, double z,
            float bodyYaw, float headYaw, float headPitch
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        if (mc.player.distanceToSqr(x, y, z) > MAX_SPAWN_DISTANCE_SQR) {
            return;
        }

        if (ACTIVE.size() >= MAX_ACTIVE_AFTERIMAGES) {
            ACTIVE.remove(0);
        }

        boolean slim = "slim".equals(player.getModelName());
        // Skip skin resolution completely when a custom silhouette texture is configured
        RaceSkinResolver.ResolvedLimbTextures resolved = (config.getTexture() == null)
                ? RaceSkinResolver.resolve(player, race, slim)
                : null;

        HumanoidArm mainArm = player.getMainArm();
        boolean mainIsRight = (mainArm == HumanoidArm.RIGHT);

        boolean mainHasItem = !player.getMainHandItem().isEmpty();
        boolean offHasItem = !player.getOffhandItem().isEmpty();
        boolean rightHandItem = mainIsRight ? mainHasItem : offHasItem;
        boolean leftHandItem = mainIsRight ? offHasItem : mainHasItem;

        boolean usingMain = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean usingOff = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND;
        boolean usingRight = mainIsRight ? usingMain : usingOff;
        boolean usingLeft = mainIsRight ? usingOff : usingMain;

        AfterimageInstance instance = new AfterimageInstance(
                x, y, z,
                bodyYaw, headYaw, headPitch,
                player.walkAnimation.position(),
                player.walkAnimation.speed(),
                player.isCrouching(),
                slim,
                rightHandItem, leftHandItem,
                usingRight, usingLeft,
                player.getAttackAnim(0.0F),
                mainArm,
                race,
                player.getSkinTextureLocation(),
                resolved,
                config,
                player.getRandom().nextLong()
        );
        ACTIVE.add(instance);
    }

    /**
     * Returns the list of currently active silhouettes for rendering.
     */
    public static List<AfterimageInstance> getActive() {
        return ACTIVE;
    }

    /**
     * Updates silhouette lifetimes once per client tick and removes expired instances.
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }

        Iterator<AfterimageInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            if (it.next().tick()) {
                it.remove();
            }
        }
    }

    /**
     * Clears all active silhouettes when disconnecting from a world or server.
     */
    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
        AfterimageRenderer.clearModels();
    }
}