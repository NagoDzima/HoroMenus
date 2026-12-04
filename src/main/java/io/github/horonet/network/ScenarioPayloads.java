package io.github.horonet.network;

import io.github.horonet.HoroNet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Packets of the Scenario Controller screen. */
public final class ScenarioPayloads {
    public static final int MAX = 8;

    private ScenarioPayloads() {}

    /** Server -> player: the controller's scenarios and its network. */
    public record Sync(BlockPos pos, boolean owner, String ssid, String subnet, boolean inNetwork, int power,
                       List<ScenarioData> scenarios) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "scenario_sync"));
        public static final StreamCodec<FriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.of((buf, p) -> {
            buf.writeBlockPos(p.pos);
            buf.writeBoolean(p.owner);
            buf.writeUtf(p.ssid, 32);
            buf.writeUtf(p.subnet, 16);
            buf.writeBoolean(p.inNetwork);
            buf.writeVarInt(p.power);
            buf.writeVarInt(Math.min(MAX, p.scenarios.size()));
            for (int i = 0; i < Math.min(MAX, p.scenarios.size()); i++) {
                p.scenarios.get(i).write(buf);
            }
        }, buf -> {
            BlockPos pos = buf.readBlockPos();
            boolean owner = buf.readBoolean();
            String ssid = buf.readUtf(32);
            String subnet = buf.readUtf(16);
            boolean in = buf.readBoolean();
            int power = buf.readVarInt();
            int n = buf.readVarInt();
            if (n > MAX) {
                throw new io.netty.handler.codec.DecoderException("too many scenarios");
            }
            List<ScenarioData> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                list.add(ScenarioData.read(buf));
            }
            return new Sync(pos, owner, ssid, subnet, in, power, list);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> server: an edit. op: 0 save (index, data), 1 add, 2 delete, 3 / 4 item from hand (trigger / action), 5 run now. */
    public record Edit(BlockPos pos, int op, int index, ScenarioData data) implements CustomPacketPayload {
        public static final int SAVE = 0;
        public static final int ADD = 1;
        public static final int DELETE = 2;
        public static final int HAND_TRIGGER = 3;
        public static final int HAND_ACTION = 4;
        public static final int RUN = 5;
        public static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "scenario_edit"));
        public static final StreamCodec<FriendlyByteBuf, Edit> STREAM_CODEC = StreamCodec.of((buf, p) -> {
            buf.writeBlockPos(p.pos);
            buf.writeVarInt(p.op);
            buf.writeVarInt(p.index);
            p.data.write(buf);
        }, buf -> new Edit(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), ScenarioData.read(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
