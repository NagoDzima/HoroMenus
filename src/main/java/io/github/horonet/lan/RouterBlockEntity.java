package io.github.horonet.lan;

import io.github.horonet.Config;
import io.github.horonet.terminal.HoroRegistry;
import io.github.horonet.terminal.TerminalBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * The heart of a HoroNet network. It covers a square area around itself (and around every repeater chained to
 * it), finds every block with an item storage inside, and gives them addresses in its subnet:
 * <ul>
 *   <li>with a DHCP server in the network, new devices get an address by themselves; without one they stay
 *       unconfigured until you give them a static address;</li>
 *   <li>with a DNS server, devices can have names (shown in the terminal); without one only their address;</li>
 *   <li>only devices with an address take part: terminal windows and ingredient pulling.</li>
 * </ul>
 * Who may use the network is decided here too (owner, a player list, or everyone).
 */
public class RouterBlockEntity extends BlockEntity {
    /** One storage or machine in the network. */
    public static final class Device {
        public final BlockPos pos;
        public ResourceLocation block;
        /** Last part of the address (10..254), 0 = no address yet. */
        public int ip;
        public String host;
        public boolean include = true;
        public boolean terminal = true;
        public boolean storage;
        /** Terminal layout: 0 tabs, 1 left dock, 2 right dock. */
        public int side;
        public int rank;

        Device(BlockPos pos, ResourceLocation block) {
            this.pos = pos;
            this.block = block;
        }

        public boolean usable() {
            return include && ip > 0;
        }
    }

    public static final int FIRST_DEVICE_IP = 10;
    /** Modded storages that crafting may take from (vanilla chests, barrels and shulker boxes always may). */
    public static final TagKey<Block> STORAGE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("horonet", "storage"));

    private UUID owner;
    private String ownerName = "";
    private String ssid = "";
    private boolean open;
    private final Map<UUID, String> allowed = new LinkedHashMap<>();
    private final LinkedHashMap<Long, Device> devices = new LinkedHashMap<>();

    // computed by scan()
    private final List<int[]> areas = new ArrayList<>();
    private final List<BlockPos> repeaters = new ArrayList<>();
    private boolean dhcp;
    private boolean dns;
    /** The subnet set by the owner ("192.168.1"); empty = the router's own default. */
    private String subnet = "";
    /** Where the router looks for its servers (last part of the address); 0 = none set. */
    private int dhcpIp;
    private int dnsIp;
    /** The servers found at those addresses in the coverage (computed by scan). */
    @Nullable private BlockPos dhcpNode;
    @Nullable private BlockPos dnsNode;
    /** Changes whenever the set of devices changes: open terminals built from an older set close. */
    private int revision;
    private int tick;

    public RouterBlockEntity(BlockPos pos, BlockState state) {
        super(HoroRegistry.ROUTER_BE.get(), pos, state);
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) {
            NetIndex.add(level, NetIndex.Kind.ROUTER, worldPosition);
            // coverage known right away (router + the repeaters it had); the full scan runs on the first tick,
            // once the neighbouring chunks had a chance to load
            areas.clear();
            areas.add(area(worldPosition, Config.SERVER.routerRadius.get()));
            for (BlockPos rp : repeaters) {
                areas.add(area(rp, Config.SERVER.repeaterRadius.get()));
            }
            tick = 39;
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            NetIndex.remove(level, NetIndex.Kind.ROUTER, worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) {
            NetIndex.remove(level, NetIndex.Kind.ROUTER, worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RouterBlockEntity router) {
        if (++router.tick % 40 == 0) {
            router.scan();
            NetView.refresh(router);
        }
    }

    void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        if (ssid.isEmpty()) {
            ssid = ownerName + "-net";
        }
        setChanged();
    }

    // ------------------------------------------------------------------ coverage and scanning

    private static int[] area(BlockPos c, int r) {
        return new int[] {c.getX() - r, c.getY() - r, c.getZ() - r, c.getX() + r, c.getY() + r, c.getZ() + r};
    }

    private static boolean inside(int[] a, BlockPos p) {
        return p.getX() >= a[0] && p.getY() >= a[1] && p.getZ() >= a[2]
                && p.getX() <= a[3] && p.getY() <= a[4] && p.getZ() <= a[5];
    }

    /** Is this position inside the network's coverage (router or any chained repeater)? */
    public boolean covers(BlockPos pos) {
        for (int[] a : areas) {
            if (inside(a, pos)) {
                return true;
            }
        }
        return false;
    }

    public List<int[]> areas() {
        return areas;
    }

    public List<BlockPos> repeaters() {
        return repeaters;
    }

    /** Re-reads the coverage, the services and every device in it. Cheap: only loaded chunks inside the areas. */
    void scan() {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        // 1) coverage: the router's square, then every repeater standing inside the coverage, chained
        List<BlockPos> known = new ArrayList<>(repeaters);
        areas.clear();
        repeaters.clear();
        areas.add(area(worldPosition, Config.SERVER.routerRadius.get()));
        int maxRep = Config.SERVER.maxRepeaters.get();
        // candidates: repeaters we can see, plus the ones we had whose chunk is not loaded now (not gone)
        Set<BlockPos> candidates = new java.util.LinkedHashSet<>(NetIndex.get(sl, NetIndex.Kind.REPEATER));
        for (BlockPos rp : known) {
            if (!sl.isLoaded(rp)) {
                candidates.add(rp);
            }
        }
        boolean grew = true;
        while (grew && repeaters.size() < maxRep) {
            grew = false;
            for (BlockPos rp : candidates) {
                if (!repeaters.contains(rp) && covers(rp) && repeaters.size() < maxRep && claimable(sl, rp)) {
                    repeaters.add(rp.immutable());
                    areas.add(area(rp, Config.SERVER.repeaterRadius.get()));
                    grew = true;
                }
            }
        }
        // 2) services
        // a server only counts when the router is told its address, it really has that address, and it is on
        dhcpNode = service(sl, NetIndex.Kind.DHCP, dhcpIp);
        dnsNode = service(sl, NetIndex.Kind.DNS, dnsIp);
        dhcp = dhcpNode != null;
        dns = dnsNode != null;

        // 3) devices: every block entity with an item storage in the coverage (loaded chunks only)
        int maxDevices = Config.SERVER.maxDevices.get();
        Set<Long> seen = new HashSet<>();
        Set<Long> chunks = new HashSet<>();
        for (int[] a : areas) {
            for (int cx = a[0] >> 4; cx <= a[3] >> 4; cx++) {
                for (int cz = a[2] >> 4; cz <= a[5] >> 4; cz++) {
                    chunks.add(ChunkPos.asLong(cx, cz));
                }
            }
        }
        boolean changed = false;
        for (long ck : chunks) {
            int cx = ChunkPos.getX(ck);
            int cz = ChunkPos.getZ(ck);
            if (!sl.hasChunk(cx, cz)) {
                continue;
            }
            LevelChunk chunk = sl.getChunk(cx, cz);
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                BlockPos p = be.getBlockPos();
                if (!covers(p) || be instanceof RouterBlockEntity
                        || be instanceof NetNodeBlockEntity || be instanceof TerminalBlockEntity) {
                    continue;
                }
                BlockState bs = be.getBlockState();
                if (bs.hasProperty(ChestBlock.TYPE) && bs.getValue(ChestBlock.TYPE) == ChestType.LEFT) {
                    continue; // a double chest is one device (its other half already holds all 54 slots)
                }
                if (sl.getCapability(Capabilities.ItemHandler.BLOCK, p, null) == null) {
                    continue;
                }
                long key = p.asLong();
                Device d = devices.get(key);
                if (d == null && devices.size() >= maxDevices) {
                    continue; // full: known devices always stay, new ones wait
                }
                seen.add(key);
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
                if (d == null) {
                    d = new Device(p.immutable(), id);
                    d.host = defaultHost(id);
                    d.terminal = terminalCount() < Config.SERVER.terminalMaxDevices.get();
                    d.rank = devices.size();
                    devices.put(key, d);
                    changed = true;
                } else if (!d.block.equals(id)) {
                    d.block = id; // replaced by another block: same spot, keeps its address
                    changed = true;
                }
                d.storage = isStorage(be);
            }
        }
        // devices that are gone: only judged where we can see (their chunk is loaded); unloaded ones keep
        // their address, name and layout
        changed |= devices.values().removeIf(d -> !seen.contains(d.pos.asLong())
                && sl.isLoaded(d.pos) && sl.hasChunk(d.pos.getX() >> 4, d.pos.getZ() >> 4));

        // 4) DHCP: addresses for new devices
        if (dhcp && sl.getBlockEntity(dhcpNode) instanceof NetNodeBlockEntity server) {
            for (Device d : devices.values()) {
                if (d.ip == 0 && d.include) {
                    int ip = freeIp(server.poolStart, server.poolEnd);
                    if (ip > 0) {
                        d.ip = ip;
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            revision++;
            setChanged();
        }
    }

    /** A repeater belongs to the first router whose coverage reaches it. */
    private boolean claimable(ServerLevel sl, BlockPos rp) {
        for (BlockPos other : NetIndex.get(sl, NetIndex.Kind.ROUTER)) {
            if (other.equals(worldPosition)) {
                continue;
            }
            if (sl.isLoaded(other) && sl.getBlockEntity(other) instanceof RouterBlockEntity r
                    && r.repeaters.contains(rp)) {
                return false;
            }
        }
        return true;
    }

    /** The server of this kind in the coverage that has the given address (and, for DHCP, is switched on). */
    @Nullable
    private BlockPos service(ServerLevel sl, NetIndex.Kind kind, int ip) {
        if (ip <= 0) {
            return null;
        }
        for (BlockPos p : NetIndex.get(sl, kind)) {
            if (covers(p) && sl.getBlockEntity(p) instanceof NetNodeBlockEntity n && n.ip == ip
                    && (kind != NetIndex.Kind.DHCP || n.enabled)) {
                return p.immutable();
            }
        }
        return null;
    }

    /** DHCP / DNS servers standing in the coverage (for address checks and the screens). */
    public java.util.List<NetNodeBlockEntity> servers() {
        java.util.List<NetNodeBlockEntity> out = new ArrayList<>();
        if (!(level instanceof ServerLevel sl)) {
            return out;
        }
        for (NetIndex.Kind k : new NetIndex.Kind[] {NetIndex.Kind.DHCP, NetIndex.Kind.DNS}) {
            for (BlockPos p : NetIndex.get(sl, k)) {
                if (covers(p) && sl.getBlockEntity(p) instanceof NetNodeBlockEntity n) {
                    out.add(n);
                }
            }
        }
        return out;
    }

    /** Is this address taken by the router (.1), a server or a device (other than {@code except})? */
    public boolean ipTaken(int ip, @Nullable Object except) {
        if (ip == 1) {
            return true;
        }
        for (Device d : devices.values()) {
            if (d != except && d.ip == ip) {
                return true;
            }
        }
        for (NetNodeBlockEntity n : servers()) {
            if (n != except && n.ip == ip) {
                return true;
            }
        }
        return false;
    }

    /** Plain storages (chests, barrels...) give items for crafting; furnaces, brewing stands and machines never. */
    private static boolean isStorage(BlockEntity be) {
        return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity
                || be.getBlockState().is(STORAGE);
    }

    /** A safe DNS-style name: letters, digits and '-', short enough for the network packets. */
    static String cleanHost(String s) {
        String c = s.toLowerCase().replaceAll("[^a-z0-9-]", "-").replaceAll("-+", "-").replaceAll("^-|-$", "");
        if (c.isEmpty()) {
            c = "device";
        }
        return c.length() > 24 ? c.substring(0, 24) : c;
    }

    private String defaultHost(ResourceLocation id) {
        String base = cleanHost(id.getPath());
        if (base.length() > 20) {
            base = base.substring(0, 20);
        }
        int n = 1;
        Set<String> used = new HashSet<>();
        for (Device d : devices.values()) {
            used.add(d.host);
        }
        while (used.contains(base + "-" + n)) {
            n++;
        }
        return base + "-" + n;
    }

    private int terminalCount() {
        int n = 0;
        for (Device d : devices.values()) {
            if (d.terminal) {
                n++;
            }
        }
        return n;
    }

    /** The first free address of the DHCP pool. */
    private int freeIp(int from, int to) {
        for (int ip = Math.max(2, from); ip <= Math.min(254, to); ip++) {
            if (!ipTaken(ip, null)) {
                return ip;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ addresses

    /** The first three parts of the subnet (10.a.b), stable for this router's position. */
    public String subnet() {
        if (!subnet.isEmpty()) {
            return subnet;
        }
        int h = worldPosition.hashCode();
        return "10." + (Math.floorMod(h >> 8, 250) + 1) + "." + (Math.floorMod(h, 250) + 1);
    }

    public String address(int last) {
        return last <= 0 ? "-" : subnet() + "." + last;
    }

    // ------------------------------------------------------------------ access

    public boolean isOwner(Player p) {
        return owner != null && owner.equals(p.getUUID());
    }

    /** A router placed without a player (commands, machines): the first one to open it becomes the owner. */
    void claimIfUnowned(Player p) {
        if (owner == null) {
            setOwner(p);
        }
    }

    public boolean allows(Player p) {
        return open || isOwner(p) || allowed.containsKey(p.getUUID());
    }

    // ------------------------------------------------------------------ getters for screens, terminal, pull

    public String ssid() {
        return ssid;
    }

    public String ownerName() {
        return ownerName;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean hasDhcp() {
        return dhcp;
    }

    public boolean hasDns() {
        return dns;
    }

    public int revision() {
        return revision;
    }

    public Map<UUID, String> allowed() {
        return allowed;
    }

    public java.util.Collection<Device> devices() {
        return devices.values();
    }

    @Nullable
    public Device device(long pos) {
        return devices.get(pos);
    }

    /** What the terminal shows: devices with an address, marked for the terminal, at most the configured count. */
    public List<Device> terminalDevices() {
        List<Device> out = new ArrayList<>();
        int max = Config.SERVER.terminalMaxDevices.get();
        for (Device d : devices.values()) {
            if (d.usable() && d.terminal && out.size() < max) {
                out.add(d);
            }
        }
        return out;
    }

    /** The name shown for a device: its DNS name when there is a DNS server, otherwise its address. */
    public String label(Device d) {
        String name = dnsName(d.ip);
        return name != null ? name : address(d.ip);
    }

    /** The DNS name of an address, when the network has a working DNS server with a record for it. */
    @Nullable
    public String dnsName(int ip) {
        if (dns && ip > 0 && level != null && dnsNode != null
                && level.getBlockEntity(dnsNode) instanceof NetNodeBlockEntity n) {
            return n.records.get(ip);
        }
        return null;
    }

    /** A suggested name for a device (used by the DNS screen). */
    public String suggestedName(Device d) {
        return d.host;
    }

    public int dhcpIp() {
        return dhcpIp;
    }

    public int dnsIp() {
        return dnsIp;
    }

    /** 0 = no address set, 1 = no (working) server at that address, 2 = working. */
    public int dhcpState() {
        return dhcpIp <= 0 ? 0 : dhcp ? 2 : 1;
    }

    public int dnsState() {
        return dnsIp <= 0 ? 0 : dns ? 2 : 1;
    }

    /** Sets the subnet ("192.168.1"); false if it is not three numbers 0-255. */
    boolean setSubnet(String s) {
        if (!s.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")) {
            return false;
        }
        for (String part : s.split("\\.")) {
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        subnet = s;
        setChanged();
        return true;
    }

    void setDhcpIp(int ip) {
        dhcpIp = ip >= 2 && ip <= 254 ? ip : 0;
        setChanged();
    }

    void setDnsIp(int ip) {
        dnsIp = ip >= 2 && ip <= 254 ? ip : 0;
        setChanged();
    }

    // ------------------------------------------------------------------ edits (validated by NetActions)

    void setSsid(String s) {
        ssid = s;
        setChanged();
    }

    void setOpen(boolean b) {
        open = b;
        setChanged();
    }

    boolean setIp(Device d, int ip) {
        if (ip != 0 && (ip < FIRST_DEVICE_IP || ip > 254)) {
            return false;
        }
        if (d.ip == ip) {
            return true;
        }
        if (ip != 0 && ipTaken(ip, d)) {
            return false; // already taken (router .1, a server or another device)
        }
        d.ip = ip;
        revision++;
        setChanged();
        return true;
    }

    void setHost(Device d, String host) {
        d.host = host;
        setChanged();
    }

    void toggleInclude(Device d) {
        d.include = !d.include;
        revision++;
        setChanged();
    }

    void toggleTerminal(Device d) {
        d.terminal = !d.terminal;
        revision++;
        setChanged();
    }

    void allow(UUID id, String name) {
        allowed.put(id, name);
        setChanged();
    }

    void disallow(String name) {
        allowed.values().removeIf(n -> n.equalsIgnoreCase(name));
        setChanged();
    }

    /** Terminal layout for the given devices (positions in terminal order). */
    public void applyLayout(List<Long> positions, List<Integer> sides, List<Integer> ranks) {
        for (int i = 0; i < positions.size() && i < sides.size() && i < ranks.size(); i++) {
            Device d = devices.get(positions.get(i));
            if (d != null) {
                int s = sides.get(i);
                d.side = s == 1 || s == 2 ? s : 0;
                d.rank = Math.max(0, Math.min(255, ranks.get(i)));
            }
        }
        setChanged();
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("ownerName", ownerName);
        tag.putString("ssid", ssid);
        tag.putBoolean("open", open);
        ListTag acl = new ListTag();
        allowed.forEach((id, name) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("name", name);
            acl.add(t);
        });
        tag.put("allowed", acl);
        ListTag list = new ListTag();
        for (Device d : devices.values()) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", d.pos.asLong());
            t.putString("block", d.block.toString());
            t.putInt("ip", d.ip);
            t.putString("host", d.host);
            t.putBoolean("include", d.include);
            t.putBoolean("terminal", d.terminal);
            t.putInt("side", d.side);
            t.putInt("rank", d.rank);
            list.add(t);
        }
        tag.put("devices", list);
        long[] reps = new long[repeaters.size()];
        for (int i = 0; i < reps.length; i++) {
            reps[i] = repeaters.get(i).asLong();
        }
        tag.putLongArray("repeaters", reps);
        tag.putString("subnet", subnet);
        tag.putInt("dhcpIp", dhcpIp);
        tag.putInt("dnsIp", dnsIp);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        ssid = tag.getString("ssid");
        open = tag.getBoolean("open");
        allowed.clear();
        ListTag acl = tag.getList("allowed", Tag.TAG_COMPOUND);
        for (int i = 0; i < acl.size() && i < 64; i++) {
            CompoundTag t = acl.getCompound(i);
            if (t.hasUUID("id")) {
                allowed.put(t.getUUID("id"), t.getString("name"));
            }
        }
        devices.clear();
        ListTag list = tag.getList("devices", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < 512; i++) {
            CompoundTag t = list.getCompound(i);
            BlockPos p = BlockPos.of(t.getLong("pos"));
            ResourceLocation id = ResourceLocation.tryParse(t.getString("block"));
            Device d = new Device(p, id != null ? id : ResourceLocation.withDefaultNamespace("chest"));
            int ip = t.getInt("ip");
            d.ip = ip >= FIRST_DEVICE_IP && ip <= 254 ? ip : 0;
            for (Device o : devices.values()) {
                if (d.ip != 0 && o.ip == d.ip) {
                    d.ip = 0; // duplicate address: DHCP (or the player) gives a new one
                }
            }
            d.host = cleanHost(t.getString("host"));
            d.include = t.getBoolean("include");
            d.terminal = t.getBoolean("terminal");
            int side = t.getInt("side");
            d.side = side == 1 || side == 2 ? side : 0;
            d.rank = Math.max(0, Math.min(255, t.getInt("rank")));
            devices.put(p.asLong(), d);
        }
        subnet = tag.getString("subnet");
        if (!subnet.isEmpty() && !subnet.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")) {
            subnet = "";
        }
        int di = tag.getInt("dhcpIp");
        dhcpIp = di >= 2 && di <= 254 ? di : 0;
        int ni = tag.getInt("dnsIp");
        dnsIp = ni >= 2 && ni <= 254 ? ni : 0;
        repeaters.clear();
        for (long r : tag.getLongArray("repeaters")) {
            if (repeaters.size() < 64) {
                repeaters.add(BlockPos.of(r));
            }
        }
        revision++;
    }
}
