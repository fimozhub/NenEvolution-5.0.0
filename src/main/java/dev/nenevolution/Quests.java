package dev.nenevolution;

import dev.nenevolution.core.Ability;
import dev.nenevolution.core.Career;
import dev.nenevolution.core.Nen;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Talking to the examiner and the arena receptionist, and what happens after duels. */
public final class Quests {
    private Quests() {}

    private static void tell(ServerPlayer p, NenCharacter who, String key, Object... args) {
        p.sendSystemMessage(Component.empty()
                .append(Component.empty().append(who.getDisplayName()).withStyle(ChatFormatting.GOLD))
                .append(": ")
                .append(Component.translatable(key, args)));
    }

    public static void examiner(ServerPlayer p, NenCharacter examiner) {
        Career c = NenEvents.data(p).career;
        switch (c.exam) {
            case Career.NOT_STARTED -> {
                c.startExam();
                tell(p, examiner, "exam.nenevolution.run", Career.RUN_BLOCKS);
            }
            case Career.RUN -> tell(p, examiner, "exam.nenevolution.run_left", (int) c.run, Career.RUN_BLOCKS);
            case Career.HUNT -> tell(p, examiner, "exam.nenevolution.hunt_left", c.kills, Career.HUNT_KILLS);
            case Career.DUEL -> {
                if (p.isCreative()) {
                    tell(p, examiner, "exam.nenevolution.survival");
                } else {
                    tell(p, examiner, "exam.nenevolution.duel");
                    examiner.startDuel(p, 40);
                }
            }
            default -> tell(p, examiner, "exam.nenevolution.done");
        }
    }

    public static void receptionist(ServerPlayer p, NenCharacter desk) {
        NenData data = NenEvents.data(p);
        Career c = data.career;
        if (p.isCreative()) {
            tell(p, desk, "exam.nenevolution.survival");
            return;
        }
        if (c.floor >= Career.TOP_FLOOR && data.nen.stage != Nen.Stage.REN) {
            tell(p, desk, "arena.nenevolution.need_nen");
            return;
        }
        if (!p.serverLevel().getEntitiesOfClass(NenCharacter.class, p.getBoundingBox().inflate(32),
                e -> e.persona == Persona.FIGHTER && e.isDuelling(p)).isEmpty()) {
            tell(p, desk, "arena.nenevolution.busy");
            return;
        }
        BlockPos pos = p.blockPosition().relative(p.getDirection(), 3);
        if (!p.serverLevel().getBlockState(pos).getCollisionShape(p.serverLevel(), pos).isEmpty()) {
            pos = p.blockPosition();
        }
        NenCharacter fighter = NenMod.CHARACTERS.get(Persona.FIGHTER).get()
                .spawn(p.serverLevel(), pos, MobSpawnType.EVENT);
        if (fighter == null) return;
        double health = 40 + c.floor * 0.4;
        fighter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        fighter.setHealth((float) health);
        fighter.temporary = true;
        fighter.nenUser = c.floor >= 180;
        fighter.startDuel(p, (float) health * 0.25f);
        tell(p, desk, "arena.nenevolution.fight", c.floor);
    }

    /** The player brought a duellist down to the finishing line. */
    public static void duelWon(ServerPlayer p, NenCharacter opponent) {
        Career c = NenEvents.data(p).career;
        Growth.reward(p, 100);
        if (opponent.persona == Persona.EXAMINER && c.passDuel()) {
            tell(p, opponent, "exam.nenevolution.passed");
            ItemStack license = new ItemStack(NenMod.LICENSE.get());
            if (!p.getInventory().add(license)) p.drop(license, false);
        } else if (opponent.persona == Persona.FIGHTER) {
            long prize = c.winArena();
            p.sendSystemMessage(Component.translatable("arena.nenevolution.won", prize, c.floor, c.jenny)
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    /** Winning a spar gives experience, and some characters teach their own technique. */
    public static void sparWon(ServerPlayer p, NenCharacter opponent) {
        Growth.reward(p, 40 + opponent.persona.power());
        Ability signature = opponent.persona.ability();
        if (signature.signature() && NenEvents.data(p).nen.learn(signature)) {
            p.sendSystemMessage(Component.translatable("message.nenevolution.learned",
                    Component.translatable("ability.nenevolution." + signature.id())).withStyle(ChatFormatting.AQUA));
            NenEvents.sync(p);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer killer && !(event.getEntity() instanceof Player)) {
            Growth.reward(killer, Math.max(1, (int) (event.getEntity().getMaxHealth() / 2)));
        }
        if (event.getEntity() instanceof Monster && event.getSource().getEntity() instanceof ServerPlayer p
                && NenEvents.data(p).career.killedMonster()) {
            p.sendSystemMessage(Component.translatable("exam.nenevolution.hunt_done").withStyle(ChatFormatting.GOLD));
        }
    }
}
