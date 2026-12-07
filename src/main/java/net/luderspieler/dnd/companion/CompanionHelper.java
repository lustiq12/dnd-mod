package net.luderspieler.dnd.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** Temporary allied mobs that follow and fight for a player. The AI is steered from outside by setting targets. */
public final class CompanionHelper {

    private static final String OWNER_KEY = "dnd_companion_owner";
    private static final String EXPIRES_KEY = "dnd_companion_expires";
    // Marks placeholder companions that still need a real entity
    private static final String TODO_KEY = "dnd_todo_dragon_companion";
    private static final int COMBAT_MEMORY_TICKS = 200;

    private CompanionHelper() {
    }

    public static boolean isCompanion(Entity entity) {
        return entity.getPersistentData().contains(OWNER_KEY);
    }

    public static void spawnTemporaryHusk(ServerPlayer owner, int lifetimeTicks) {
        ServerLevel level = owner.level();
        Husk husk = EntityType.HUSK.create(level, EntitySpawnReason.EVENT);
        if (husk == null) return;

        double angle = owner.getRandom().nextDouble() * Math.PI * 2;
        double x = owner.getX() + Math.cos(angle) * 2;
        double z = owner.getZ() + Math.sin(angle) * 2;
        husk.setPos(x, owner.getY(), z);
        husk.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, owner.getY(), z)),
                EntitySpawnReason.EVENT, null);
        husk.setPersistenceRequired();
        husk.setCustomName(Component.literal("Dragon Companion (TODO)"));

        CompoundTag nbt = husk.getPersistentData();
        nbt.putString(OWNER_KEY, owner.getStringUUID());
        nbt.putLong(EXPIRES_KEY, level.getGameTime() + lifetimeTicks);
        nbt.putBoolean(TODO_KEY, true);

        level.addFreshEntity(husk);
    }

    static void tick(Husk husk) {
        if (!(husk.level() instanceof ServerLevel level)) return;
        CompoundTag nbt = husk.getPersistentData();

        ServerPlayer owner = findOwner(level, nbt);
        long expires = nbt.getLong(EXPIRES_KEY).orElse(0L);
        if (owner == null || !owner.isAlive() || level.getGameTime() >= expires) {
            husk.discard();
            return;
        }

        LivingEntity target = recentEnemy(owner);
        if (target != null) {
            if (husk.getTarget() != target) husk.setTarget(target);
        } else if (husk.getTarget() == null) {
            double distSqr = husk.distanceToSqr(owner);
            if (distSqr > 900) husk.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (distSqr > 36) husk.getNavigation().moveTo(owner, 1.1);
        }
    }

    private static ServerPlayer findOwner(ServerLevel level, CompoundTag nbt) {
        try {
            UUID id = UUID.fromString(nbt.getString(OWNER_KEY).orElse(""));
            return level.getPlayerByUUID(id) instanceof ServerPlayer sp ? sp : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Whoever hit the owner or got hit by the owner in the last seconds. */
    private static LivingEntity recentEnemy(ServerPlayer owner) {
        LivingEntity attacker = owner.getLastHurtByMob();
        if (valid(owner, attacker) && owner.tickCount - owner.getLastHurtByMobTimestamp() < COMBAT_MEMORY_TICKS) {
            return attacker;
        }
        LivingEntity victim = owner.getLastHurtMob();
        if (valid(owner, victim) && owner.tickCount - owner.getLastHurtMobTimestamp() < COMBAT_MEMORY_TICKS) {
            return victim;
        }
        return null;
    }

    private static boolean valid(Player owner, LivingEntity e) {
        return e != null && e.isAlive() && e != owner && !(e instanceof Player) && !isCompanion(e);
    }
}