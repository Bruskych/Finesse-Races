package org.bruskych.finesse_races.gameplay.abilities.core.psychosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.SyncPsychosisS2CPacket;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages server-side eye-contact detection, psychosis intensity [0.0..1.0],
 * involuntary melee attacks, peak-intensity teleportation, and client state syncing.
 */
@Mod.EventBusSubscriber(modid = FinesseRaces.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PsychosisManager {

    // Datapack blacklist of non-occluding blocks (e.g., solid doors/trapdoors) that block sight when their shape hits the ray
    public static final TagKey<Block> SIGHT_BLOCKERS_TAG = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(FinesseRaces.MOD_ID, "psychosis_sight_blockers")
    );

    // Datapack whitelist of head items (e.g., carved pumpkins, #forge:heads, custom masks) that hide eyes from psychosis
    public static final TagKey<Item> PSYCHOSIS_MASKS_TAG = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath(FinesseRaces.MOD_ID, "psychosis_masks")
    );

    // Cooldown between forced psychosis teleports (60 ticks = 3 seconds)
    private static final long TELEPORT_COOLDOWN_TICKS = 60L;

    // Grace period of continuous eye contact before psychosis starts building (10 ticks = 0.5 seconds)
    private static final int STARE_GRACE_TICKS = 0;

    private static final Map<UUID, Integer> SERVER_STARE_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> SERVER_INTENSITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> CLIENT_INTENSITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_TELEPORT_TIME = new ConcurrentHashMap<>();

    // Delay before blinking back to solid ground after a mid-air psychosis strike (4 ticks = 0.2 seconds)
    private static final long AIR_RETURN_DELAY_TICKS = 4L;

    private static final Map<UUID, PendingReturn> PENDING_RETURNS = new ConcurrentHashMap<>();

    /**
     * Stores the player's origin position and rotation for an automatic return blink after a mid-air strike.
     */
    private record PendingReturn(
            ResourceKey<Level> dimension,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            long returnTick
    ) {
    }

    /**
     * Prevents instantiation of this static manager.
     */
    private PsychosisManager() {
    }

    /**
     * Returns the current psychosis intensity {@code [0.0, 1.0]} for a player on their active side.
     */
    public static float getIntensity(Player player) {
        if (player == null) {
            return 0.0F;
        }
        boolean isClient = player.level() != null && player.level().isClientSide();
        return (isClient ? CLIENT_INTENSITY : SERVER_INTENSITY).getOrDefault(player.getUUID(), 0.0F);
    }

    /**
     * Updates a player's synced psychosis intensity on the client.
     */
    public static void setClientIntensity(UUID playerUuid, float intensity) {
        if (intensity <= 0.001F) {
            CLIENT_INTENSITY.remove(playerUuid);
        } else {
            CLIENT_INTENSITY.put(playerUuid, Mth.clamp(intensity, 0.0F, 1.0F));
        }
    }

    /**
     * Removes a single player's cached client psychosis intensity.
     */
    public static void removeClientPlayer(UUID playerUuid) {
        CLIENT_INTENSITY.remove(playerUuid);
    }

    /**
     * Clears all client-side psychosis intensities on disconnect.
     */
    public static void clearClientState() {
        CLIENT_INTENSITY.clear();
    }

    /**
     * Processes eye contact, intensity buildup/decay, involuntary attacks, and peak teleportation.
     */
    public static void tickPlayer(
            Player rawPlayer,
            double maxDistance,
            float buildupPerTick,
            float decayPerTick,
            float attackThreshold
    ) {
        if (!(rawPlayer instanceof ServerPlayer player)) {
            return;
        }

        // Handle scheduled return blink if the player just struck a flying/mid-air target
        tickPendingReturn(player);

        UUID uuid = player.getUUID();
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
            SERVER_STARE_TICKS.remove(uuid);
            updateIntensity(player, 0.0F);
            return;
        }

        LivingEntity staringEntity = findMutualEyeContactTarget(player, maxDistance);
        float current = SERVER_INTENSITY.getOrDefault(uuid, 0.0F);

        if (staringEntity != null) {
            int stareTicks = SERVER_STARE_TICKS.getOrDefault(uuid, 0) + 1;
            SERVER_STARE_TICKS.put(uuid, stareTicks);

            // Wait 0.5 seconds of continuous eye contact before starting shake/noise
            if (stareTicks < STARE_GRACE_TICKS) {
                return;
            }

            float next = Mth.clamp(current + buildupPerTick, 0.0F, 1.0F);
            updateIntensity(player, next);

            double reach = player.getEntityReach();
            double distSqr = player.getEyePosition().distanceToSqr(staringEntity.getEyePosition());

            if (distSqr <= reach * reach) {
                // Within melee reach: involuntarily attack with the main-hand item on cooldown
                if (next >= attackThreshold && player.getAttackStrengthScale(0.5F) >= 0.9F) {
                    player.swing(InteractionHand.MAIN_HAND, true);
                    player.attack(staringEntity);
                }
            } else if (next >= 1.0F) {
                // Out of melee reach at peak intensity: teleport directly in front of the observer's eyes
                tryPsychosisTeleport(player, staringEntity);
            }
        } else {
            SERVER_STARE_TICKS.remove(uuid);
            if (current > 0.0F) {
                float next = Math.max(0.0F, current - decayPerTick);
                updateIntensity(player, next);
            }
        }
    }

    /**
     * Checks whether an entity is looking back at the player's eyes.
     * For {@link Mob} entities, clamps the required vertical pitch to {@link Mob#getMaxHeadXRot()}
     * so short mobs (wolves, cats, pigs, etc.) looking up at a tall Enderian still register eye contact.
     */
    private static boolean isEntityLookingBack(LivingEntity entity, Vec3 dirToPlayer, double tolerance) {
        if (entity instanceof Mob mob) {
            double horizDist = Math.hypot(dirToPlayer.x, dirToPlayer.z);
            float requiredYaw = (float) (Mth.atan2(dirToPlayer.z, dirToPlayer.x) * (180.0D / Math.PI)) - 90.0F;
            float requiredPitch = (float) -(Mth.atan2(dirToPlayer.y, horizDist) * (180.0D / Math.PI));

            // Mobs cannot tilt their head past getMaxHeadXRot() (usually 40 deg), so compare against their max possible pitch
            float maxPitch = Math.max(10.0F, mob.getMaxHeadXRot());
            float clampedPitch = Mth.clamp(requiredPitch, -maxPitch, maxPitch);

            float maxAngleDeg = (float) Math.max(12.0D, Math.toDegrees(Math.acos(Mth.clamp(tolerance, -1.0D, 1.0D))) * 1.35D);
            float yawDiff = Math.abs(Mth.degreesDifference(mob.getYHeadRot(), requiredYaw));
            float pitchDiff = Math.abs(Mth.degreesDifference(mob.getXRot(), clampedPitch));

            return yawDiff <= maxAngleDeg && pitchDiff <= maxAngleDeg;
        }

        Vec3 entityLook = entity.getViewVector(1.0F).normalize();
        return entityLook.dot(dirToPlayer) >= tolerance;
    }

    /**
     * Finds the closest non-Ender living entity within {@code maxDistance} that shares mutual
     * direct eye contact and unobstructed line of sight with the player.
     */
    private static LivingEntity findMutualEyeContactTarget(ServerPlayer player, double maxDistance) {
        Vec3 playerEyes = player.getEyePosition();
        Vec3 playerLook = player.getViewVector(1.0F).normalize();

        // Narrow search box along the player's view ray instead of scanning behind the player
        AABB searchBox = player.getBoundingBox().expandTowards(playerLook.scale(maxDistance)).inflate(2.0D);
        List<LivingEntity> candidates = player.level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> isEligibleObserver(player, entity)
        );

        LivingEntity closest = null;
        double closestDistSqr = maxDistance * maxDistance;

        for (LivingEntity entity : candidates) {
            Vec3 entityEyes = entity.getEyePosition();
            Vec3 playerToEntity = entityEyes.subtract(playerEyes);
            double distSqr = playerToEntity.lengthSqr();
            if (distSqr < 0.01D || distSqr > closestDistSqr) {
                continue;
            }

            double dist = Math.sqrt(distSqr);
            Vec3 dirPlayerToEntity = playerToEntity.scale(1.0D / dist);

            // 1. Player is looking at the entity's eyes/face (slightly more forgiving up close for long-snout mobs like wolves)
            double playerDot = playerLook.dot(dirPlayerToEntity);
            double tolerance = 1.0D - (0.045D / Math.max(1.0D, dist));
            double playerTolerance = (dist < 4.0D) ? Math.min(tolerance, 0.94D) : tolerance;
            if (playerDot < playerTolerance) {
                continue;
            }

            // 2. Entity is looking directly back into the player's eyes (accounts for Mob's 40-degree neck pitch limit)
            if (!isEntityLookingBack(entity, dirPlayerToEntity.scale(-1.0D), tolerance)) {
                continue;
            }

            // 3. No opaque blocks, slabs/stairs, or other entities obstructing the eye-to-eye ray
            if (!hasClearVisualLineOfSight(player, entity, playerEyes, entityEyes)) {
                continue;
            }

            closest = entity;
            closestDistSqr = distSqr;
        }

        return closest;
    }

    /**
     * Returns {@code true} if the entity can trigger psychosis (excludes Endermen, Enderian players,
     * entities wearing a sight-hiding mask/pumpkin/head, spectators, invisible entities, and dead entities).
     */
    private static boolean isEligibleObserver(ServerPlayer self, LivingEntity entity) {
        if (entity == self || !entity.isAlive() || entity.isSpectator() || entity.isInvisible()) {
            return false;
        }
        if (entity instanceof EnderMan) {
            return false;
        }
        if (entity instanceof Player otherPlayer) {
            AbstractRace otherRace = RaceManager.getRaceOfPlayer(otherPlayer);
            if (otherRace != null && "enderian".equals(otherRace.getId())) {
                return false;
            }
        }
        // Entities wearing a pumpkin, mob head, or sight mask hide their eyes from psychosis
        if (isWearingSightMask(entity)) {
            return false;
        }
        return true;
    }

    /**
     * Returns {@code true} if the entity's eyes are hidden by a carved pumpkin, a vanilla or modded
     * mob skull ({@link AbstractSkullBlock}), a snow golem pumpkin, or an item in {@link #PSYCHOSIS_MASKS_TAG}.
     */
    private static boolean isWearingSightMask(LivingEntity entity) {
        // Snow golems store their pumpkin in a dedicated flag instead of the head armor slot
        if (entity instanceof SnowGolem snowGolem && snowGolem.hasPumpkin()) {
            return true;
        }

        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (head.isEmpty()) {
            return false;
        }

        // Covers carved pumpkins, #forge:heads, and custom datapack masks/goggles
        if (head.is(PSYCHOSIS_MASKS_TAG)) {
            return true;
        }

        // Automatically covers all vanilla mob skulls and modded skull blocks
        return head.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof AbstractSkullBlock;
    }

    /**
     * Teleports the player directly in front of the staring entity's eyes (from any state:
     * riding, flying, swimming) with Enderman sound, portal particles, and afterimage VFX.
     */
    private static void tryPsychosisTeleport(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Long lastTp = LAST_TELEPORT_TIME.get(player.getUUID());
        if (lastTp != null && (now - lastTp) < TELEPORT_COOLDOWN_TICKS) {
            return;
        }

        // Compute a safe spot ~1.4 blocks directly in front of the target's gaze
        Vec3 targetLookHoriz = new Vec3(target.getViewVector(1.0F).x, 0.0D, target.getViewVector(1.0F).z);
        if (targetLookHoriz.lengthSqr() < 1.0E-4D) {
            targetLookHoriz = player.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D);
        }
        targetLookHoriz = targetLookHoriz.normalize();

        double destX = target.getX() + targetLookHoriz.x * 1.4D;
        double destY = target.getY();
        double destZ = target.getZ() + targetLookHoriz.z * 1.4D;

        // Fallback to target's exact position if the spot in front is blocked by a solid wall
        BlockPos destBlock = BlockPos.containing(destX, destY, destZ);
        if (!level.getBlockState(destBlock).getCollisionShape(level, destBlock).isEmpty()) {
            destX = target.getX();
            destY = target.getY();
            destZ = target.getZ();
        }

        // Dismount or stop elytra flight so the teleport works cleanly from any state
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }

        // Fire Forge's EnderEntity teleport event so RaceVfxServerHandler spawns our ghost afterimage
        EntityTeleportEvent.EnderEntity tpEvent = new EntityTeleportEvent.EnderEntity(player, destX, destY, destZ);
        if (MinecraftForge.EVENT_BUS.post(tpEvent)) {
            return;
        }

        LAST_TELEPORT_TIME.put(player.getUUID(), now);

        double oldX = player.getX();
        double oldY = player.getY();
        double oldZ = player.getZ();
        float oldYaw = player.getYRot();
        float oldPitch = player.getXRot();
        double halfHeight = player.getBbHeight() * 0.5D;

        // Origin sound & portal particles
        level.playSound(null, oldX, oldY, oldZ, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.PORTAL, oldX, oldY + halfHeight, oldZ, 24, 0.35D, 0.6D, 0.35D, 0.15D);

        // Aim the player directly into the target's eyes upon arrival
        double finalX = tpEvent.getTargetX();
        double finalY = tpEvent.getTargetY();
        double finalZ = tpEvent.getTargetZ();
        Vec3 lookDir = target.getEyePosition().subtract(finalX, finalY + player.getEyeHeight(), finalZ);
        float yaw = (float) (Mth.atan2(lookDir.z, lookDir.x) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(lookDir.y, Math.hypot(lookDir.x, lookDir.z)) * (180.0D / Math.PI)));

        player.teleportTo(level, finalX, finalY, finalZ, yaw, pitch);

        // Destination sound & portal particles
        level.playSound(null, finalX, finalY, finalZ, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.PORTAL, finalX, finalY + halfHeight, finalZ, 24, 0.35D, 0.6D, 0.35D, 0.15D);

        // Immediately swing and strike the observer
        player.swing(InteractionHand.MAIN_HAND, true);
        player.attack(target);

        // If there is no solid ground or water beneath the destination, blink right back after 0.2s
        if (!hasSafeFooting(level, finalX, finalY, finalZ)) {
            player.resetFallDistance();
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            PENDING_RETURNS.put(
                    player.getUUID(),
                    new PendingReturn(level.dimension(), oldX, oldY, oldZ, oldYaw, oldPitch, now + AIR_RETURN_DELAY_TICKS)
            );
        }
    }

    /**
     * Keeps a mid-air striker hovering briefly and blinks them back to their origin spot once the delay elapses.
     */
    private static void tickPendingReturn(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PendingReturn pending = PENDING_RETURNS.get(uuid);
        if (pending == null) {
            return;
        }

        if (!player.isAlive() || player.isSpectator() || !player.level().dimension().equals(pending.dimension())) {
            PENDING_RETURNS.remove(uuid);
            return;
        }

        ServerLevel level = player.serverLevel();
        if (level.getGameTime() < pending.returnTick()) {
            // Brief hover so the player does not fall or take fall damage during the 0.2s mid-air strike
            player.resetFallDistance();
            Vec3 vel = player.getDeltaMovement();
            if (vel.y < 0.0D) {
                player.setDeltaMovement(vel.x, 0.0D, vel.z);
                player.hurtMarked = true;
            }
            return;
        }

        PENDING_RETURNS.remove(uuid);

        // Fire EnderEntity teleport event so a second Ghost Afterimage stays behind in mid-air
        EntityTeleportEvent.EnderEntity returnEvent = new EntityTeleportEvent.EnderEntity(
                player, pending.x(), pending.y(), pending.z()
        );
        if (MinecraftForge.EVENT_BUS.post(returnEvent)) {
            return;
        }

        double halfHeight = player.getBbHeight() * 0.5D;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.15F);
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + halfHeight, player.getZ(), 20, 0.35D, 0.6D, 0.35D, 0.15D);

        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.teleportTo(level, returnEvent.getTargetX(), returnEvent.getTargetY(), returnEvent.getTargetZ(), pending.yaw(), pending.pitch());

        level.playSound(null, returnEvent.getTargetX(), returnEvent.getTargetY(), returnEvent.getTargetZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.15F);
        level.sendParticles(ParticleTypes.PORTAL, returnEvent.getTargetX(), returnEvent.getTargetY() + halfHeight, returnEvent.getTargetZ(), 20, 0.35D, 0.6D, 0.35D, 0.15D);
    }

    /**
     * Returns {@code true} if there is solid ground within 2 blocks directly below the given position.
     */
    private static boolean hasSafeFooting(ServerLevel level, double x, double y, double z) {
        for (double offset = 0.15D; offset <= 2.15D; offset += 1.0D) {
            BlockPos checkPos = BlockPos.containing(x, y - offset, z);
            if (!level.getBlockState(checkPos).getCollisionShape(level, checkPos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the eye-to-eye ray between two entities is unobstructed by opaque blocks
     * or other entities, while allowing sight through transparent blocks (glass, panes, ice, bars, leaves, water).
     */
    private static boolean hasClearVisualLineOfSight(
            ServerPlayer player,
            LivingEntity target,
            Vec3 from,
            Vec3 to
    ) {
        if (isBlockedByBlocks(player.serverLevel(), from, to)) {
            return false;
        }
        return !isBlockedByEntity(player, target, from, to);
    }

    /**
     * Traverses blocks along the ray segment using Minecraft's {@code BlockGetter.traverseBlocks}.
     * Blocks sight on opaque cubes, lava, slabs/stairs, and blocks listed in {@link #SIGHT_BLOCKERS_TAG}
     * (testing actual collision shape so open doors/trapdoors and half-slabs only block when truly in the way).
     */
    private static boolean isBlockedByBlocks(ServerLevel level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(
                from,
                to,
                level,
                (lvl, pos) -> {
                    if (!lvl.isLoaded(pos)) {
                        return Boolean.TRUE;
                    }
                    BlockState state = lvl.getBlockState(pos);

                    // Full opaque blocks (stone, planks, concrete, packed ice, double slabs, etc.) block sight
                    if (state.canOcclude()) {
                        return Boolean.TRUE;
                    }

                    // Lava is opaque (unlike water, which lets sight pass through)
                    if (state.getFluidState().is(FluidTags.LAVA)) {
                        return Boolean.TRUE;
                    }

                    // Slabs, stairs, and blacklisted blocks (e.g., solid doors/trapdoors) are checked by actual shape
                    if (state.getBlock() instanceof SlabBlock
                            || state.getBlock() instanceof StairBlock
                            || state.is(SIGHT_BLOCKERS_TAG)) {
                        if (state.getCollisionShape(lvl, pos).clip(from, to, pos) != null) {
                            return Boolean.TRUE;
                        }
                    }

                    // Glass, tinted glass, panes, ice, bars, fences, leaves, grass, water, open doors, etc. allow sight
                    return null;
                },
                lvl -> Boolean.FALSE
        );
    }

    /**
     * Checks whether any other visible, pickable entity (mob, player, armor stand, boat, etc.)
     * stands directly between the two eye positions.
     */
    private static boolean isBlockedByEntity(
            ServerPlayer player,
            LivingEntity target,
            Vec3 from,
            Vec3 to
    ) {
        AABB rayBox = new AABB(from, to).inflate(0.2D);
        List<Entity> blockers = player.level().getEntities(
                player,
                rayBox,
                e -> e != target && e.isAlive() && !e.isSpectator() && !e.isInvisible() && e.isPickable()
        );

        for (Entity blocker : blockers) {
            if (blocker.getBoundingBox().clip(from, to).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Updates the server intensity cache and syncs to tracking clients only when changed.
     */
    private static void updateIntensity(ServerPlayer player, float value) {
        UUID uuid = player.getUUID();
        float clamped = (value < 0.005F) ? 0.0F : Mth.clamp(value, 0.0F, 1.0F);
        Float previous = (clamped == 0.0F) ? SERVER_INTENSITY.remove(uuid) : SERVER_INTENSITY.put(uuid, clamped);

        float prevVal = (previous != null) ? previous : 0.0F;
        if (Math.abs(prevVal - clamped) > 0.01F || (clamped == 0.0F && prevVal > 0.0F)) {
            FRNetwork.sendToTrackingAndSelf(new SyncPsychosisS2CPacket(uuid, clamped), player);
        }
    }

    /**
     * Cleans up server state when a player logs out.
     */
    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        SERVER_STARE_TICKS.remove(uuid);
        SERVER_INTENSITY.remove(uuid);
        LAST_TELEPORT_TIME.remove(uuid);
        PENDING_RETURNS.remove(uuid);
    }

    /**
     * Clears all server psychosis caches when the server stops.
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER_STARE_TICKS.clear();
        SERVER_INTENSITY.clear();
        LAST_TELEPORT_TIME.clear();
        PENDING_RETURNS.clear();
    }
}