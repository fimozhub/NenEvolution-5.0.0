package dev.nenevolution;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public final class Net {
    private Net() {}

    /** Client to server: switch a mode or stance. The server validates it. */
    public record Toggle(int mode) implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(NenMod.id("toggle"));
        public static final StreamCodec<ByteBuf, Toggle> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Toggle::mode, Toggle::new);
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static final int COMBAT = 10, MEDITATE = 11, CAST = 12, NEXT = 13, SPECIAL = 14, EN = 15;
    /** Spend one point on stat n: SPEND + n; ten points: SPEND_TEN + n; choose martial art n: ART + n. */
    public static final int SPEND = 20, SPEND_TEN = 40, ART = 60;
    /** Cast packet values above the techniques: a martial art's special move, and En. */
    public static final int CAST_ART = 100, CAST_EN = 200;

    /** Server to client: someone started a technique. targetId is -1 without a target. */
    public record Cast(int casterId, int ability, int targetId) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(NenMod.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cast::casterId, ByteBufCodecs.VAR_INT, Cast::ability,
                ByteBufCodecs.VAR_INT, Cast::targetId, Cast::new);
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the player's own character sheet, in the order of ClientState's SHEET_ constants. */
    public record Sheet(List<Integer> values) implements CustomPacketPayload {
        public static final Type<Sheet> TYPE = new Type<>(NenMod.id("sheet"));
        public static final StreamCodec<ByteBuf, Sheet> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Sheet::values, Sheet::new);
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: one player's Nen state. See NenEvents for the bits of flags. */
    public record State(int entityId, int stage, int mode, int progress, int aura, int flags)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(NenMod.id("state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::entityId, ByteBufCodecs.VAR_INT, State::stage,
                ByteBufCodecs.VAR_INT, State::mode, ByteBufCodecs.VAR_INT, State::progress,
                ByteBufCodecs.VAR_INT, State::aura, ByteBufCodecs.VAR_INT, State::flags, State::new);
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("5");
        r.playToServer(Toggle.TYPE, Toggle.CODEC, (msg, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) NenEvents.toggle(player, msg.mode());
        });
        r.playToClient(Cast.TYPE, Cast.CODEC,
                (msg, ctx) -> ClientState.accept(msg, ctx.player().level().getGameTime()));
        r.playToClient(Sheet.TYPE, Sheet.CODEC, (msg, ctx) -> ClientState.accept(msg));
        r.playToClient(State.TYPE, State.CODEC,
                (msg, ctx) -> ClientState.accept(msg, ctx.player().getId() == msg.entityId()));
    }
}
