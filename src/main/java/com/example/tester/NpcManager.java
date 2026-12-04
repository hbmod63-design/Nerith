package com.example.tester;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcManager {

    private static final String CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final TesterPlugin plugin;
    private final Map<String, Player> byName = new LinkedHashMap<>();
    private final Set<UUID> ids = ConcurrentHashMap.newKeySet();
    private final Random random = new Random();

    public NpcManager(TesterPlugin plugin) {
        this.plugin = plugin;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public boolean exists(String name) {
        return byName.containsKey(key(name));
    }

    public Player get(String name) {
        return byName.get(key(name));
    }

    public boolean isNpc(Player p) {
        return ids.contains(p.getUniqueId());
    }

    public List<Player> all() {
        return new ArrayList<>(byName.values());
    }

    public String randomName() {
        String prefix = plugin.getConfig().getString("name-prefix", "");
        int len = Math.max(1, Math.min(16 - prefix.length(), plugin.getConfig().getInt("random-name-length", 8)));
        StringBuilder sb = new StringBuilder(prefix);
        for (int i = 0; i < len; i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    public boolean spawn(String name, Location loc) {
        if (exists(name) || Bukkit.getPlayerExact(name) != null) return false;

        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        ServerLevel level = ((CraftWorld) loc.getWorld()).getHandle();
        GameProfile profile = new GameProfile(
                UUID.nameUUIDFromBytes(("NPC:" + name).getBytes(StandardCharsets.UTF_8)), name);

        ServerPlayer handle = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);

        ids.add(profile.getId());
        server.getPlayerList().placeNewPlayer(connection, handle,
                CommonListenerCookie.createInitial(profile, false));

        // Force the tab-list entry to be sent to every online player
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(
                        ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME),
                List.of(handle)));

        Player npc = handle.getBukkitEntity();
        npc.teleport(loc);
        byName.put(key(name), npc);
        return true;
    }

    public boolean remove(String name) {
        Player npc = get(name);
        if (npc == null) return false;
        ServerPlayer handle = ((CraftPlayer) npc).getHandle();
        ((CraftServer) Bukkit.getServer()).getServer().getPlayerList().remove(handle);
        forget(npc);
        return true;
    }

    // Clears our records of an NPC without touching the server player list
    public void forget(Player p) {
        ids.remove(p.getUniqueId());
        byName.remove(key(p.getName()));
    }

    public void removeAll() {
        for (Player p : all()) {
            remove(p.getName());
        }
    }

    public void respawn(String name) {
        Player npc = get(name);
        if (npc == null) return;
        Location loc = npc.getLocation();
        String n = npc.getName();
        remove(n);
        spawn(n, loc);
    }

    public boolean say(String name, String message) {
        Player npc = get(name);
        if (npc == null) return false;
        npc.chat(message);
        return true;
    }

    public void startWalking() {
        long interval = plugin.getConfig().getLong("walk.interval-minutes", 3L) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int steps = plugin.getConfig().getInt("walk.steps", 8);
            for (Player npc : all()) {
                walk(npc, steps);
            }
        }, interval, interval);
    }

    private void walk(Player npc, int stepsLeft) {
        if (stepsLeft <= 0 || !npc.isOnline()) return;

        int[] d = DIRS[random.nextInt(DIRS.length)];
        Location base = npc.getLocation();
        for (int dy : new int[]{0, 1, -1}) {
            Location target = base.clone().add(d[0], dy, d[1]);
            if (isStandable(target)) {
                npc.teleport(target);
                break;
            }
        }

        long delay = plugin.getConfig().getLong("walk.step-delay-ticks", 10L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> walk(npc, stepsLeft - 1), delay);
    }

    private boolean isStandable(Location feet) {
        Block ground = feet.clone().add(0, -1, 0).getBlock();
        Block body = feet.getBlock();
        Block head = feet.clone().add(0, 1, 0).getBlock();
        return ground.isSolid() && !body.isSolid() && !head.isSolid();
    }
}
