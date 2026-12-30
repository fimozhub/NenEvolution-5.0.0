package dev.nenevolution;

import dev.nenevolution.core.Art;
import dev.nenevolution.core.Nen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Special moves of the martial arts, and En. */
public final class Martial {
    private Martial() {}

    private static final class Blow {
        final ServerPlayer player;
        final LivingEntity target;
        final Art art;
        final float damage;
        int ticks;

        Blow(ServerPlayer player, LivingEntity target, Art art, float damage, int ticks) {
            this.player = player;
            this.target = target;
            this.art = art;
            this.damage = damage;
            this.ticks = ticks;
        }
    }

    private static final List<Blow> PENDING = new ArrayList<>();

    /** Whether the attacker stands behind the victim's back. */
    static boolean behind(LivingEntity attacker, LivingEntity victim) {
        Vec3 look = Vec3.directionFromRotation(0, victim.yBodyRot);
        Vec3 to = attacker.position().subtract(victim.position()).multiply(1, 0, 1);
        return to.lengthSqr() > 1.0E-4 && look.dot(to.normalize()) < -0.3;
    }

    static void special(ServerPlayer p) {
        Nen n = NenEvents.data(p).nen;
        if (!n.combat || n.artCooldown > 0) return;
        n.artCooldown = n.art.cooldown;
        n.meditating = false;
        Art art = n.art;
        LivingEntity target = Hatsu.aim(p);
        if (target != null && p.distanceTo(target) > (art == Art.ASSASSIN ? 10 : 5)) target = null;
        if (art == Art.ASSASSIN && target != null) slipBehind(p, target);
        float damage = (float) (2 + n.grow.art[art.ordinal()] * 0.08);
        switch (art) {
            case BOXING -> {
                for (int i = 0; i < 3; i++) PENDING.add(new Blow(p, target, art, damage * 0.7f, 4 + i * 3));
            }
            case KARATE -> PENDING.add(new Blow(p, target, art, damage * 2.2f, 6));
            case SHINGEN -> PENDING.add(new Blow(p, null, art, damage * 1.3f, 6));
            default -> PENDING.add(new Blow(p, target, art, damage * 1.6f, 6));
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                new Net.Cast(p.getId(), Net.CAST_ART + art.ordinal(), target == null ? -1 : target.getId()));
    }

    /** Rhythm Echo: a short disappearing step to the enemy's back. */
    private static void slipBehind(ServerPlayer p, LivingEntity target) {
        Vec3 spot = target.position().subtract(Vec3.directionFromRotation(0, target.yBodyRot).scale(1.3));
        if (!p.level().noCollision(p, p.getBoundingBox().move(spot.subtract(p.position())))) return;
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 25, 0, false, false));
        p.teleportTo(spot.x, spot.y, spot.z);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
    }

    static void en(ServerPlayer p, double radius) {
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e != p && e.distanceTo(p) <= radius)) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Cast(p.getId(), Net.CAST_EN, (int) radius));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        List<Blow> due = new ArrayList<>();
        for (Iterator<Blow> it = PENDING.iterator(); it.hasNext(); ) {
            Blow b = it.next();
            if (--b.ticks <= 0) {
                due.add(b);
                it.remove();
            }
        }
        due.forEach(Martial::land);
    }

    private static void land(Blow b) {
        ServerPlayer p = b.player;
        if (!p.isAlive() || p.isRemoved()) return;
        if (b.art == Art.SHINGEN) {
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.5),
                    e -> e != p && e.isAlive())) {
                strike(p, e, b.damage, 1.5);
            }
        } else if (b.target != null && b.target.isAlive() && b.target.level() == p.level() && p.distanceTo(b.target) < 6) {
            strike(p, b.target, b.damage, b.art == Art.KARATE ? 2 : b.art == Art.BOXING ? 0.3 : 0.8);
        }
    }

    /** Goes through the normal melee rules, so strength, Ren and art bonuses apply. */
    private static void strike(ServerPlayer p, LivingEntity target, float damage, double knockback) {
        target.invulnerableTime = 0;
        target.hurt(p.damageSources().playerAttack(p), damage);
        target.knockback(knockback, p.getX() - target.getX(), p.getZ() - target.getZ());
    }
}
