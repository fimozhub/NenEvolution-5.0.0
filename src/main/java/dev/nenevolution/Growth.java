package dev.nenevolution;

import dev.nenevolution.core.Art;
import dev.nenevolution.core.Nen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Experience, and turning attribute points into the game's attributes. */
public final class Growth {
    private Growth() {}

    public static void reward(ServerPlayer p, int xp) {
        Nen n = NenEvents.data(p).nen;
        if (n.grow.addXp(xp) > 0) {
            p.sendSystemMessage(Component.translatable("message.nenevolution.level_up", n.grow.level, n.grow.points)
                    .withStyle(ChatFormatting.GREEN));
            NenEvents.sync(p);
        }
    }

    public static void apply(ServerPlayer p) {
        Nen n = NenEvents.data(p).nen;
        set(p, Attributes.MOVEMENT_SPEED, "speed", n.grow.speedBonus(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p, Attributes.ATTACK_SPEED, "attack_speed", n.grow.speedBonus() + (n.art == Art.BOXING ? 0.15 : 0),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p, Attributes.MAX_HEALTH, "vitality", n.grow.healthBonus(), AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(ServerPlayer p, Holder<Attribute> attribute, String name, double value,
                            AttributeModifier.Operation operation) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return;
        ResourceLocation id = NenMod.id(name);
        AttributeModifier old = instance.getModifier(id);
        if (old == null ? value == 0 : old.amount() == value) return;
        instance.removeModifier(id);
        if (value != 0) instance.addPermanentModifier(new AttributeModifier(id, value, operation));
    }
}
