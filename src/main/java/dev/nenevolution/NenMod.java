package dev.nenevolution;

import dev.nenevolution.entity.NenCharacter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod(NenMod.ID)
public final class NenMod {
    public static final String ID = "nenevolution";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<NenData>> NEN = ATTACHMENTS.register("nen",
            () -> AttachmentType.serializable(NenData::new).copyOnDeath().build());

    public static final DeferredItem<Item> LICENSE = ITEMS.register("hunter_license",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final Map<Persona, DeferredHolder<EntityType<?>, EntityType<NenCharacter>>> CHARACTERS =
            new EnumMap<>(Persona.class);
    private static final List<DeferredItem<Item>> EGGS = new ArrayList<>();

    static {
        for (Persona persona : Persona.values()) {
            DeferredHolder<EntityType<?>, EntityType<NenCharacter>> type = ENTITIES.register(persona.id(),
                    () -> EntityType.Builder.<NenCharacter>of((t, level) -> new NenCharacter(t, level, persona), MobCategory.MISC)
                            .sized(0.6f, 1.8f).build(persona.id()));
            CHARACTERS.put(persona, type);
            EGGS.add(ITEMS.register(persona.id() + "_spawn_egg",
                    () -> new DeferredSpawnEggItem(type, persona.eggBack, persona.eggSpots, new Item.Properties())));
        }
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.nenevolution"))
                .icon(() -> EGGS.get(0).get().getDefaultInstance())
                .displayItems((params, out) -> {
                    out.accept(LICENSE.get());
                    EGGS.forEach(egg -> out.accept(egg.get()));
                })
                .build());
    }

    public NenMod(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(this::attributes);
        modBus.addListener(Net::register);
        NeoForge.EVENT_BUS.register(NenEvents.class);
        NeoForge.EVENT_BUS.register(Hatsu.class);
        NeoForge.EVENT_BUS.register(Quests.class);
        NeoForge.EVENT_BUS.register(Martial.class);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        CHARACTERS.values().forEach(type -> event.put(type.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .build()));
    }
}
