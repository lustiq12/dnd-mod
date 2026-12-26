package net.luderspieler.dnd.spells;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Everything a spell needs to know about one cast; unused values are null. */
public record SpellContext(ServerPlayer caster, LivingEntity target, BlockPos clicked, BlockPos adjacent,
                           double range, Vec3 hitPos) {

    public ServerLevel level() {
        return caster.level();
    }

    public Vec3 hand() {
        return caster.getEyePosition().add(caster.getViewVector(1.0F).scale(0.8)).subtract(0, 0.25, 0);
    }

    /** Instant raycast: first creature or block in view, otherwise the point at maximum range. */
    public static SpellContext aimed(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getViewVector(1.0F);
        HitResult blockHit = caster.pick(range, 0.0f, false);
        double maxDist = blockHit.getType() == HitResult.Type.BLOCK ? eye.distanceTo(blockHit.getLocation()) : range;
        Vec3 reach = eye.add(look.scale(range));
        AABB box = caster.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(caster, eye, reach, box,
                e -> e instanceof LivingEntity && e.isAlive(), maxDist * maxDist);

        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return new SpellContext(caster, living, null, null, range, hit.getLocation());
        }
        return new SpellContext(caster, null, null, null, range, eye.add(look.scale(maxDist)));
    }
}