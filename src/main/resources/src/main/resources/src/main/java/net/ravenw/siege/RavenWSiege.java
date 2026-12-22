package net.ravenw.siege;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RavenWSiege extends JavaPlugin implements CommandExecutor, Listener {

    private boolean siegeActive = false;
    private String attackerClan = "";
    private String defenderClan = "";
    
    private int currentRound = 1;
    private int attackerRoundWins = 0;
    private int defenderRoundWins = 0;
    
    private int attackerScore = 0;
    private int defenderScore = 0;
    private int roundTimeLeft = 1200;
    
    private Location siegeArena;
    private final Map<UUID, String> playerClans = new HashMap<>();
    private final String PREFIX = ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "RAVENW SIEGE " + ChatColor.DARK_GRAY + "» " + ChatColor.GRAY;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadArenaFromConfig();
        getCommand("ravenw").setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("RavenW Siege Eklentisi hatasiz aktif edildi!");
    }

    private void loadArenaFromConfig() {
        if (getConfig().contains("arena")) {
            this.siegeArena = getConfig().getLocation("arena");
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        if (args.length < 2 || !args[0].equalsIgnoreCase("siege")) {
            sendHelp(player);
            return true;
        }

        switch (args[1].toLowerCase()) {
            case "setarena":
                if (!player.hasPermission("ravenw.admin")) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Bunun için yetkin yok!");
                    return true;
                }
                siegeArena = player.getLocation();
                getConfig().set("arena", siegeArena);
                saveConfig();
                player.sendMessage(PREFIX + ChatColor.GREEN + "RavenW Kuşatma arenası kalıcı olarak kaydedildi!");
                break;

            case "klansec":
                if (args.length < 3) {
                    player.sendMessage(PREFIX + "Kullanım: /ravenw siege klansec <KlanAdi>");
                    return true;
                }
                playerClans.put(player.getUniqueId(), args[2]);
                player.sendMessage(PREFIX + "Klanın " + ChatColor.LIGHT_PURPLE + args[2] + ChatColor.GRAY + " olarak ayarlandı.");
                break;

            case "baslat":
                if (!player.hasPermission("ravenw.admin")) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Kuşatmayı sadece yetkililer başlatabilir!");
                    return true;
                }
                if (siegeActive) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Zaten aktif bir RavenW kuşatması var!");
                    return true;
                }
                if (siegeArena == null) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Önce /ravenw siege setarena ile arena yerini ayarla!");
                    return true;
                }
                if (args.length < 4) {
                    player.sendMessage(PREFIX + "Kullanım: /ravenw siege baslat <SaldiranKlan> <SavunanKlan>");
                    return true;
                }
                startSiege(args[2], args[3]);
                break;

            case "durdur":
                if (!player.hasPermission("ravenw.admin")) return true;
                siegeActive = false;
                Bukkit.broadcastMessage(PREFIX + ChatColor.RED + "Kuşatma yetkili tarafından iptal edildi!");
                break;

            case "katil":
                if (!siegeActive || siegeArena == null) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Şu anda aktif bir kuşatma yok!");
                    return true;
                }
                String pClan = playerClans.getOrDefault(player.getUniqueId(), "");
                if (!pClan.equalsIgnoreCase(attackerClan) && !pClan.equalsIgnoreCase(defenderClan)) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Bu kuşatmaya sadece " + attackerClan + " ve " + defenderClan + " klanı üyeleri katılabilir!");
                    return true;
                }
                player.teleport(siegeArena);
                player.sendMessage(PREFIX + ChatColor.GREEN + "RavenW Kuşatma arenasına ışınlandın!");
                break;

            case "skor":
                if (!siegeActive) {
                    player.sendMessage(PREFIX + ChatColor.RED + "Aktif bir kuşatma bulunmuyor.");
                    return true;
                }
                sendScoreboard(player);
                break;

            default:
                sendHelp(player);
                break;
        }
        return true;
    }
    private void startSiege(String attacker, String defender) {
        this.siegeActive = true;
        this.attackerClan = attacker;
        this.defenderClan = defender;
        this.currentRound = 1;
        this.attackerRoundWins = 0;
        this.defenderRoundWins = 0;
        startRound();

        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(PREFIX + ChatColor.GOLD + "BÜYÜK RAVENW KUŞATMASI BAŞLADI!");
        Bukkit.broadcastMessage(PREFIX + ChatColor.RED + attackerClan + ChatColor.GRAY + " vs " + ChatColor.BLUE + defenderClan);
        Bukkit.broadcastMessage(PREFIX + "Savaştaki klan üyeleri katılmak için: " + ChatColor.YELLOW + "/ravenw siege katil");
        Bukkit.broadcastMessage("");
    }

    private void startRound() {
        this.attackerScore = 0;
        this.defenderScore = 0;
        this.roundTimeLeft = 1200;

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!siegeActive) {
                    cancel();
                    return;
                }
                if (roundTimeLeft <= 0) {
                    endRound();
                    cancel();
                    return;
                }
                roundTimeLeft--;
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    private void endRound() {
        String roundWinner;
        if (attackerScore >= defenderScore) {
            attackerRoundWins++;
            roundWinner = attackerClan;
        } else {
            defenderRoundWins++;
            roundWinner = defenderClan;
        }

        Bukkit.broadcastMessage(PREFIX + ChatColor.LIGHT_PURPLE + currentRound + ". Oturumu " + ChatColor.GOLD + roundWinner + ChatColor.LIGHT_PURPLE + " kazandı!");

        if (attackerRoundWins == 2 || defenderRoundWins == 2) {
            String finalWinner = (attackerRoundWins == 2) ? attackerClan : defenderClan;
            Bukkit.broadcastMessage(PREFIX + ChatColor.GREEN + "" + ChatColor.BOLD + "KUŞATMA BİTTİ! Kazanan Klan: " + finalWinner);
            siegeActive = false;
        } else {
            currentRound++;
            Bukkit.broadcastMessage(PREFIX + ChatColor.YELLOW + currentRound + ". Oturum başlıyor!");
            startRound();
        }
    }

    @EventHandler
    public void onFriendlyFire(EntityDamageByEntityEvent event) {
        if (!siegeActive) return;
        if (!(event.getEntity() instanceof Player) || !(event.getDamager() instanceof Player)) return;

        Player victim = (Player) event.getEntity();
        Player damager = (Player) event.getDamager();

        String victimClan = playerClans.getOrDefault(victim.getUniqueId(), "");
        String damagerClan = playerClans.getOrDefault(damager.getUniqueId(), "");

        if (!victimClan.isEmpty() && victimClan.equalsIgnoreCase(damagerClan)) {
            event.setCancelled(true);
            damager.sendMessage(PREFIX + ChatColor.RED + "Kendi klan arkadaşına vuramazsın!");
        }
    }

    @EventHandler
    public void onPlayerKill(PlayerDeathEvent event) {
        if (!siegeActive) return;
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null) return;

        String killerClan = playerClans.getOrDefault(killer.getUniqueId(), "");
        if (killerClan.equalsIgnoreCase(attackerClan)) {
            attackerScore += 10;
            Bukkit.broadcastMessage(PREFIX + ChatColor.RED + killer.getName() + ChatColor.GRAY + " rakip avladı! (+10 Puan)");
        } else if (killerClan.equalsIgnoreCase(defenderClan)) {
            defenderScore += 10;
            Bukkit.broadcastMessage(PREFIX + ChatColor.BLUE + killer.getName() + ChatColor.GRAY + " rakip avladı! (+10 Puan)");
        }
    }

    private void sendScoreboard(Player player) {
        player.sendMessage(ChatColor.DARK_PURPLE + "=== RAVENW SIEGE DURUMU ===");
        player.sendMessage(ChatColor.GRAY + "Oturum: " + ChatColor.YELLOW + currentRound + "/3");
        player.sendMessage(ChatColor.RED + attackerClan + ": " + ChatColor.WHITE + attackerScore + " Puan (Tur: " + attackerRoundWins + ")");
        player.sendMessage(ChatColor.BLUE + defenderClan + ": " + ChatColor.WHITE + defenderScore + " Puan (Tur: " + defenderRoundWins + ")");
        player.sendMessage(ChatColor.GRAY + "Kalan Süre: " + ChatColor.GREEN + (roundTimeLeft / 60) + " dk " + (roundTimeLeft % 60) + " sn");
    }

    private void sendHelp(Player player) {
        player.sendMessage(PREFIX + ChatColor.YELLOW + "RavenW Siege Komutları:");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege setarena - Arena yerini kaydeder");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege klansec <Klan> - Klanını ayarlar");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege baslat <Saldiran> <Savunan> - Başlatır");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege durdur - Kuşatmayı iptal eder");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege katil - Savaştaki klanları arenaya alır");
        player.sendMessage(ChatColor.GRAY + "/ravenw siege skor - Anlık skoru gösterir");
    }
}
