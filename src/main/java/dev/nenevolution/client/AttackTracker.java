package dev.nenevolution.client;

import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Art;
import dev.nenevolution.core.Moves;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Notices when a player in the combat stance strikes and picks the next move of the combo. */
@EventBusSubscriber(modid = NenMod.ID, value = Dist.CLIENT)
public final class AttackTracker {
    private AttackTracker() {}

    private static final class State {
        boolean swinging;
        int swingTime, combo;
        long start = -100;
    }

    private static final Map<AbstractClientPlayer, State> STATES = new WeakHashMap<>();

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        for (AbstractClientPlayer p : mc.level.players()) {
            State s = STATES.computeIfAbsent(p, k -> new State());
            boolean began = p.swinging && (!s.swinging || p.swingTime < s.swingTime);
            s.swinging = p.swinging;
            s.swingTime = p.swingTime;
            // Digging also swings the arm; that is not an attack.
            boolean digging = p == mc.player && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
            if (began && !digging && ClientState.combat(p.getId()) && now - s.start >= 8) {
                s.combo = now - s.start < 26 ? s.combo + 1 : 0;
                s.start = now;
            }
        }
    }

    /** The current attack frame of a player or character, or null. */
    static float[] frame(LivingEntity entity, float partial) {
        if (entity instanceof NenCharacter c) {
            int step = switch (c.action()) {
                case NenCharacter.PUNCH_RIGHT -> 0;
                case NenCharacter.PUNCH_LEFT -> 1;
                case NenCharacter.KICK -> 2;
                case NenCharacter.UPPERCUT -> 3;
                default -> -1;
            };
            return step < 0 ? null
                    : Moves.sample(Moves.combo(c.persona.art(), step, false), c.tickCount + partial - c.actionStart);
        }
        if (!(entity instanceof AbstractClientPlayer p) || ClientState.meditating(p.getId())) return null;
        Art art = Art.values()[Math.min(ClientState.art(p.getId()), Art.values().length - 1)];
        ClientState.Casting special = ClientState.SPECIALS.get(p.getId());
        if (special != null) {
            float[] f = Moves.sample(Moves.special(Art.values()[special.ability()]),
                    p.level().getGameTime() - special.start() + partial);
            if (f != null) return f;
        }
        State s = STATES.get(p);
        if (s == null || !ClientState.combat(p.getId())) return null;
        return Moves.sample(Moves.combo(art, s.combo, !p.getMainHandItem().isEmpty()),
                p.level().getGameTime() - s.start + partial);
    }
}
