package com.example.tester;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class NpcListener implements Listener {

    private final TesterPlugin plugin;

    public NpcListener(TesterPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (plugin.npcs().isNpc(p)) return;
        // A real player took an NPC's name: remove the NPC silently
        if (plugin.npcs().exists(p.getName())) {
            plugin.npcs().remove(p.getName());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (!plugin.npcs().isNpc(p)) return;
        // NPC leaving should not produce a quit message
        e.quitMessage(null);
        plugin.getLogger().info("NPC left the server: " + p.getName());
        plugin.npcs().forget(p);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        String npcName = plugin.commandMode().get(p.getUniqueId());
        if (npcName == null) return;

        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());

        Bukkit.getScheduler().runTask(plugin, () -> {
            Player npc = plugin.npcs().get(npcName);
            if (npc == null) {
                plugin.commandMode().remove(p.getUniqueId());
                p.sendMessage("That NPC is gone. Command mode off.");
                return;
            }
            Bukkit.dispatchCommand(npc, text);
        });
    }
}
