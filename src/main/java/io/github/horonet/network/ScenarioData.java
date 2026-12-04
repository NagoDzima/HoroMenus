package io.github.horonet.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * One automation of a Scenario Controller: WHEN (trigger) -> THEN (action). Devices are given by their network
 * address (last part); items by their id ("" = any item). Shared by the block entity, the packets and the screen.
 */
public final class ScenarioData {
    // triggers
    public static final int T_REDSTONE = 0;
    public static final int T_INTERVAL = 1;
    public static final int T_BELOW = 2;
    public static final int T_ABOVE = 3;
    public static final int T_DAY = 4;
    public static final int T_NIGHT = 5;
    public static final int T_PLAYER = 6;
    public static final int TRIGGERS = 7;
    // actions
    public static final int A_PULSE = 0;
    public static final int A_ON = 1;
    public static final int A_OFF = 2;
    public static final int A_MOVE = 3;
    public static final int A_MESSAGE = 4;
    public static final int ACTIONS = 5;

    public String name = "";
    public boolean enabled = true;
    public int trigger = T_INTERVAL;
    public int tDevice;
    public String tItem = "";
    public int tCount = 16;
    public int tSeconds = 10;
    public int action = A_PULSE;
    public int aFrom;
    public int aTo;
    public String aItem = "";
    public int aCount = 64;
    public String aText = "";
    /** How many times it fired (shown on the screen). */
    public int fired;

    public ScenarioData copy() {
        ScenarioData c = new ScenarioData();
        c.name = name;
        c.enabled = enabled;
        c.trigger = trigger;
        c.tDevice = tDevice;
        c.tItem = tItem;
        c.tCount = tCount;
        c.tSeconds = tSeconds;
        c.action = action;
        c.aFrom = aFrom;
        c.aTo = aTo;
        c.aItem = aItem;
        c.aCount = aCount;
        c.aText = aText;
        c.fired = fired;
        return c;
    }

    /** Keeps every value in a sane range (anything from a packet goes through this). */
    public ScenarioData clean() {
        name = cut(name, 24);
        trigger = Math.floorMod(trigger, TRIGGERS);
        action = Math.floorMod(action, ACTIONS);
        tDevice = ip(tDevice);
        aFrom = ip(aFrom);
        aTo = ip(aTo);
        tItem = cut(tItem, 64);
        aItem = cut(aItem, 64);
        tCount = Math.max(0, Math.min(100000, tCount));
        tSeconds = Math.max(1, Math.min(3600, tSeconds));
        aCount = Math.max(1, Math.min(100000, aCount));
        aText = cut(aText, 64);
        return this;
    }

    private static int ip(int v) {
        return v >= 2 && v <= 254 ? v : 0;
    }

    private static String cut(String s, int n) {
        if (s == null) {
            return "";
        }
        return s.length() > n ? s.substring(0, n) : s;
    }

    public net.minecraft.nbt.CompoundTag save() {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putString("name", name);
        t.putBoolean("on", enabled);
        t.putInt("trigger", trigger);
        t.putInt("tDevice", tDevice);
        t.putString("tItem", tItem);
        t.putInt("tCount", tCount);
        t.putInt("tSeconds", tSeconds);
        t.putInt("action", action);
        t.putInt("aFrom", aFrom);
        t.putInt("aTo", aTo);
        t.putString("aItem", aItem);
        t.putInt("aCount", aCount);
        t.putString("aText", aText);
        t.putInt("fired", fired);
        return t;
    }

    public static ScenarioData load(net.minecraft.nbt.CompoundTag t) {
        ScenarioData d = new ScenarioData();
        d.name = t.getString("name");
        d.enabled = t.getBoolean("on");
        d.trigger = t.getInt("trigger");
        d.tDevice = t.getInt("tDevice");
        d.tItem = t.getString("tItem");
        d.tCount = t.getInt("tCount");
        d.tSeconds = t.getInt("tSeconds");
        d.action = t.getInt("action");
        d.aFrom = t.getInt("aFrom");
        d.aTo = t.getInt("aTo");
        d.aItem = t.getString("aItem");
        d.aCount = t.getInt("aCount");
        d.aText = t.getString("aText");
        d.fired = Math.max(0, t.getInt("fired"));
        return d.clean();
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(name, 24);
        buf.writeBoolean(enabled);
        buf.writeVarInt(trigger);
        buf.writeVarInt(tDevice);
        buf.writeUtf(tItem, 64);
        buf.writeVarInt(tCount);
        buf.writeVarInt(tSeconds);
        buf.writeVarInt(action);
        buf.writeVarInt(aFrom);
        buf.writeVarInt(aTo);
        buf.writeUtf(aItem, 64);
        buf.writeVarInt(aCount);
        buf.writeUtf(aText, 64);
        buf.writeVarInt(fired);
    }

    public static ScenarioData read(FriendlyByteBuf buf) {
        ScenarioData d = new ScenarioData();
        d.name = buf.readUtf(24);
        d.enabled = buf.readBoolean();
        d.trigger = buf.readVarInt();
        d.tDevice = buf.readVarInt();
        d.tItem = buf.readUtf(64);
        d.tCount = buf.readVarInt();
        d.tSeconds = buf.readVarInt();
        d.action = buf.readVarInt();
        d.aFrom = buf.readVarInt();
        d.aTo = buf.readVarInt();
        d.aItem = buf.readUtf(64);
        d.aCount = buf.readVarInt();
        d.aText = buf.readUtf(64);
        d.fired = buf.readVarInt();
        return d.clean();
    }
}
