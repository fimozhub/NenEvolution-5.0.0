package dev.nenevolution;

import dev.nenevolution.core.Ability;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Server side of the techniques: a wind-up, then the effect lands. */
public final class Hatsu {
    private Hatsu() {}

    public static final double RANGE = 16;

    private static final class Pending {
        final LivingEntity caster, target;
        final Ability ability;
        final double power;
        int ticks;

        Pending(LivingEntity caster, LivingEntity target, Ability ability, double power, int ticks) {
            this.caster = caster;
            this.target = target;
            this.ability = ability;
            this.power = power;
            this.ticks = ticks;
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    /** The living thing closest to the line of sight, or null. */
    public static LivingEntity aim(LivingEntity caster) {
        Vec3 eye = caster.getEyePosition(), look = caster.getLookAngle();
        LivingEntity best = null;
        double bestDot = 0.93;
        for (LivingEntity e : caster.level().getEntitiesOfClass(LivingEntity.class,
                caster.getBoundingBox().inflate(RANGE), e -> e != caster && e.isAlive() && !e.isSpectator())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double distance = to.length();
            if (distance > RANGE || distance < 0.1) continue;
            double dot = to.scale(1 / distance).dot(look) + (distance < 3 ? 0.15 : 0);
            if (dot > bestDot && caster.hasLineOfSight(e)) {
                bestDot = dot;
                best = e;
            }
        }
        return best;
    }

    public static void cast(LivingEntity caster, LivingEntity target, Ability ability, double power) {
        int delay = ability.windup;
        if (ability == Ability.ORB && target != null) delay += (int) (caster.distanceTo(target) / 1.2);
        PENDING.add(new Pending(caster, target, ability, power, delay));
        if (ability.signature()) {
            // The name of the technique, spoken aloud.
            Player hears = caster instanceof Player p ? p : target instanceof Player t ? t : null;
            if (hears != null) {
                hears.displayClientMessage(Component.translatable("chant.nenevolution." + ability.id()), true);
            }
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster,
                new Net.Cast(caster.getId(), ability.ordinal(), target == null ? -1 : target.getId()));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        List<Pending> due = new ArrayList<>();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (--p.ticks <= 0) {
                due.add(p);
                it.remove();
            }
        }
        due.forEach(Hatsu::release);
    }

    private static void release(Pending p) {
        LivingEntity caster = p.caster, target = p.target;
        if (!caster.isAlive() || caster.isRemoved()) return;
        boolean hasTarget = target != null && target.isAlive() && target.level() == caster.level()
                && caster.distanceTo(target) <= RANGE + 2 && caster.hasLineOfSight(target);
        if (p.ability == Ability.FIST) {
            Vec3 point = caster.position().add(caster.getLookAngle().scale(2));
            for (LivingEntity e : caster.level().getEntitiesOfClass(LivingEntity.class,
                    caster.getBoundingBox().move(point.subtract(caster.position())).inflate(1.8), e -> e != caster)) {
                // A character strikes only the one it is angry with.
                if (!(caster instanceof Player) && e != target) continue;
                hit(caster, e, 10 * p.power);
                e.knockback(1.2, caster.getX() - e.getX(), caster.getZ() - e.getZ());
            }
            return;
        }
        if (!hasTarget) return;
        switch (p.ability) {
            case JAJANKEN -> {
                // Rock: slow to charge, only works up close.
                if (caster.distanceTo(target) > 5) return;
                hit(caster, target, 18 * p.power);
                target.knockback(2.2, caster.getX() - target.getX(), caster.getZ() - target.getZ());
            }
            case NARUKAMI -> {
                hit(caster, target, 10 * p.power);
                slow(target, MobEffects.MOVEMENT_SLOWDOWN, 50, 6);
                slow(target, MobEffects.WEAKNESS, 50, 1);
            }
            case GUM -> {
                hit(caster, target, 4 * p.power);
                Vec3 to = caster.position().subtract(target.position());
                Vec3 pull = to.normalize().scale(Math.min(2, 0.2 * to.length()));
                target.setDeltaMovement(pull.x, 0.45, pull.z);
                target.hurtMarked = true;
            }
            case BOLT -> {
                hit(caster, target, 8 * p.power);
                slow(target, MobEffects.MOVEMENT_SLOWDOWN, 40, 3);
            }
            case ORB -> hit(caster, target, 7 * p.power);
            case CHAIN -> {
                hit(caster, target, 3 * p.power);
                Vec3 pull = caster.position().subtract(target.position()).normalize().scale(0.9 * p.power);
                target.setDeltaMovement(pull.x, 0.3, pull.z);
                target.hurtMarked = true;
                slow(target, MobEffects.MOVEMENT_SLOWDOWN, 60, 5);
            }
            case THREADS -> {
                hit(caster, target, 2 * p.power);
                slow(target, MobEffects.MOVEMENT_SLOWDOWN, 60, 6);
                slow(target, MobEffects.WEAKNESS, 60, 1);
            }
            case DRAIN -> {
                hit(caster, target, 6 * p.power);
                caster.heal((float) (4 * p.power));
            }
            default -> { }
        }
    }

    private static void hit(LivingEntity caster, LivingEntity target, double damage) {
        target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) damage);
    }

    private static void slow(LivingEntity target, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
                             int ticks, int amplifier) {
        target.addEffect(new MobEffectInstance(effect, ticks, amplifier));
    }
}
