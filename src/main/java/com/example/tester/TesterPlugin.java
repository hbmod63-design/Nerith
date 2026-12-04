package com.example.tester;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TesterPlugin extends JavaPlugin {

    private NpcManager npcs;
    private final Map<UUID, String> commandMode = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        npcs = new NpcManager(this);
        getServer().getPluginManager().registerEvents(new NpcListener(this), this);
        npcs.startWalking();
        getLogger().info("Tester enabled");
    }

    @Override
    public void onDisable() {
        npcs.removeAll();
    }

    public NpcManager npcs() {
        return npcs;
    }

    public Map<UUID, String> commandMode() {
        return commandMode;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase()) {
            case "npcspawn" -> spawnCmd(sender, args);
            case "cmdnpc" -> cmdNpc(sender, args);
            case "mnpc" -> mnpc(sender, args);
            case "snpc" -> snpc(sender, args);
            case "removenpc" -> removeCmd(sender, args);
            default -> { return false; }
        }
        return true;
    }

    private void spawnCmd(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return;
        }
        String name = args.length > 0 ? args[0] : npcs.randomName();
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            p.sendMessage("Invalid name: letters, digits and _ only, max 16 characters.");
            return;
        }
        if (npcs.spawn(name, p.getLocation())) {
            p.sendMessage("Spawned NPC: " + name);
        } else {
            p.sendMessage("That name is already used by an NPC or an online player.");
        }
    }

    private void cmdNpc(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return;
        }
        if (args.length == 0) {
            if (npcs.all().isEmpty()) {
                p.sendMessage("No NPCs online.");
                return;
            }
            p.sendMessage(Component.text("Pick an NPC:", NamedTextColor.GOLD));
            for (Player npc : npcs.all()) {
                p.sendMessage(Component.text(" - " + npc.getName(), NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.runCommand("/cmdnpc " + npc.getName())));
            }
            return;
        }
        if (args[0].equalsIgnoreCase("off")) {
            commandMode.remove(p.getUniqueId());
            p.sendMessage("Command mode off.");
            return;
        }
        Player npc = npcs.get(args[0]);
        if (npc == null) {
            p.sendMessage("No such NPC.");
            return;
        }
        commandMode.put(p.getUniqueId(), npc.getName());
        p.sendMessage("Type commands without / as " + npc.getName() + ". Use /cmdnpc off to stop.");
    }

    private void mnpc(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("Usage: /mnpc <npc> <message>");
            return;
        }
        String msg = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        if (!npcs.say(args[0], msg)) {
            sender.sendMessage("No such NPC.");
        }
    }

    private void snpc(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("Usage: /snpc <npc> <skin player name>");
            return;
        }
        Player npc = npcs.get(args[0]);
        if (npc == null) {
            sender.sendMessage("No such NPC.");
            return;
        }
        String npcName = npc.getName();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "sr set " + npcName + " " + args[1]);
        // Respawn after a short delay so SkinsRestorer applies the new skin on join
        Bukkit.getScheduler().runTaskLater(this, () -> npcs.respawn(npcName), 40L);
        sender.sendMessage("Setting skin of " + npcName + " to " + args[1] + "...");
    }

    private void removeCmd(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage("Usage: /removenpc <npc|all>");
            return;
        }
        if (args[0].equalsIgnoreCase("all")) {
            npcs.removeAll();
            sender.sendMessage("All NPCs removed.");
            return;
        }
        sender.sendMessage(npcs.remove(args[0]) ? "Removed " + args[0] : "No such NPC.");
    }
}
