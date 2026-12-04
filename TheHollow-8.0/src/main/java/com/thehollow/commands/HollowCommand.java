package com.thehollow.commands;

import com.thehollow.TheHollowPlugin;
import com.thehollow.ai.HollowAction;
import com.thehollow.ai.HollowBrain;
import com.thehollow.managers.BookManager;
import com.thehollow.managers.PlayerData;
import com.thehollow.managers.PlayerDataManager;
import com.thehollow.managers.WorldAnomalyManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class HollowCommand implements CommandExecutor, TabCompleter {
    private static final String PREFIX = ChatColor.DARK_GRAY + "[" + ChatColor.GRAY + "H" + ChatColor.DARK_GRAY + "] " + ChatColor.RESET;

    private final TheHollowPlugin plugin;
    private final PlayerDataManager dm;
    private final WorldAnomalyManager am;
    private final BookManager bm;
    private final HollowBrain brain;

    public HollowCommand(TheHollowPlugin plugin, PlayerDataManager dm, WorldAnomalyManager am, BookManager bm, HollowBrain brain) {
        this.plugin = plugin;
        this.dm = dm;
        this.am = am;
        this.bm = bm;
        this.brain = brain;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("hollow.admin")) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Sem permissao.");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender, 1);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "help", "ajuda", "?" -> {
                int page = 1;
                if (args.length >= 2) {
                    try {
                        page = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) { }
                }
                sendHelp(sender, page);
            }
            case "fakejoin", "glitch" -> handleFakeJoin(sender, args);
            case "status" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData d = dm.get(target);
                long mins = d.getTotalMinutes();
                int hitRate = d.getTotalEvents() > 0
                    ? (int) Math.round((d.getNoticedEvents() * 100.0) / d.getTotalEvents())
                    : 0;
                sender.sendMessage(PREFIX + ChatColor.WHITE + target.getName()
                    + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "nivel " + ChatColor.RED + d.getCurrentLevel()
                    + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "tempo " + ChatColor.YELLOW + (mins / 60) + "h " + (mins % 60) + "m"
                    + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "eficacia IA " + ChatColor.AQUA + hitRate + "% (" + d.getNoticedEvents() + "/" + d.getTotalEvents() + ")");
            }
            case "ai" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData d = dm.get(target);
                Location base = d.getBaseLocation();
                String baseStr = (base != null)
                    ? base.getBlockX() + ", " + base.getBlockY() + ", " + base.getBlockZ()
                    : "ainda aprendendo";

                sender.sendMessage(PREFIX + ChatColor.WHITE + "Memoria da IA Q-Learning (" + target.getName() + "):");
                sender.sendMessage(ChatColor.DARK_GRAY + "  Perfil psicologico: " + ChatColor.AQUA + brain.classifyProfile(d));
                sender.sendMessage(ChatColor.DARK_GRAY + "  Base: " + ChatColor.GRAY + baseStr
                    + ChatColor.DARK_GRAY + " | Camada favorita: " + ChatColor.GRAY + "Y=" + Math.round(d.getAverageMiningY()));
                sender.sendMessage(ChatColor.DARK_GRAY + "  Reacoes notadas: " + ChatColor.AQUA + d.getNoticedEvents() + "/" + d.getTotalEvents());
                for (String line : brain.formatTopLearnedStrategies(d)) {
                    sender.sendMessage(ChatColor.DARK_GRAY + "  - " + ChatColor.GRAY + line);
                }
            }
            case "map" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData d = dm.get(target);
                sender.sendMessage(PREFIX + ChatColor.WHITE + "Mapa Mental da IA (" + target.getName() + "):");
                sender.sendMessage(ChatColor.DARK_GRAY + "  Base: " + ChatColor.GRAY + formatLoc(d.getBaseLocation()));
                sender.sendMessage(ChatColor.DARK_GRAY + "  Bau rastreado: " + ChatColor.GRAY + formatLoc(d.getChestLocation()));
                sender.sendMessage(ChatColor.DARK_GRAY + "  Fornalha rastreada: " + ChatColor.GRAY + formatLoc(d.getFurnaceLocation()));
                sender.sendMessage(ChatColor.DARK_GRAY + "  Rotas memorizadas: " + ChatColor.YELLOW + d.getHabitWaypoints().size());
            }
            case "list" -> {
                sender.sendMessage(PREFIX + ChatColor.GRAY + "jogadores online:");
                for (Player p : Bukkit.getOnlinePlayers()) {
                    PlayerData d = dm.get(p);
                    sender.sendMessage(ChatColor.WHITE + " - " + p.getName() + ChatColor.DARK_GRAY + " » "
                        + ChatColor.RED + "nv " + d.getCurrentLevel() + ChatColor.DARK_GRAY + " | "
                        + ChatColor.YELLOW + d.getTotalMinutes() + " min");
                }
            }
            case "level" -> {
                if (args.length < 3) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "/hollow level <player> <0-10>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "nao encontrado: " + args[1]);
                    return true;
                }
                int lv;
                try {
                    lv = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "invalido");
                    return true;
                }
                if (lv < 0 || lv > 10) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "0-10 apenas");
                    return true;
                }
                PlayerData d = dm.get(target);
                d.setCurrentLevel(lv);
                dm.save(target);
                sender.sendMessage(PREFIX + ChatColor.GREEN + target.getName() + " → nivel " + ChatColor.RED + lv);
            }
            case "addtime" -> {
                if (args.length < 3) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "/hollow addtime <player> <min>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "nao encontrado: " + args[1]);
                    return true;
                }
                long addMin;
                try {
                    addMin = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "invalido");
                    return true;
                }
                PlayerData d = dm.get(target);
                d.setTotalMinutesOnline(Math.max(0L, d.getTotalMinutesOnline() + addMin));
                am.updateLevel(target, d);
                dm.save(target);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "+" + addMin + " min → " + target.getName() + " nivel " + ChatColor.RED + d.getCurrentLevel());
            }
            case "force" -> {
                if (args.length < 2) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "/hollow force <player> [1-10]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "nao encontrado: " + args[1]);
                    return true;
                }
                PlayerData d = dm.get(target);
                int lv = (args.length >= 3) ? parseLevel(args[2], Math.max(1, d.getCurrentLevel())) : Math.max(1, d.getCurrentLevel());
                am.forceSmartAction(target, d, lv);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "IA executou '" + d.getLastAction().getId() + "' em " + ChatColor.YELLOW + target.getName());
            }
            case "event" -> {
                if (args.length < 3) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "/hollow event <player> <tipo>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "nao encontrado: " + args[1]);
                    return true;
                }
                PlayerData d = dm.get(target);
                if (am.forceNamedAction(target, d, args[2])) {
                    sender.sendMessage(PREFIX + ChatColor.GREEN + "vestigio '" + args[2] + "' executado em " + ChatColor.YELLOW + target.getName());
                } else {
                    sender.sendMessage(PREFIX + ChatColor.RED + "tipo desconhecido. Use /hollow help 2");
                }
            }
            case "book" -> {
                if (args.length < 2) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "Use: /hollow book <1-6|all> [player]");
                    return true;
                }
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;

                if (args[1].equalsIgnoreCase("all")) {
                    bm.giveAllBooks(target);
                    return true;
                }
                try {
                    int num = Integer.parseInt(args[1]);
                    if (num < 1 || num > 6) {
                        sender.sendMessage(PREFIX + ChatColor.RED + "Escolha um caderno de 1 a 6 (ou 'all').");
                        return true;
                    }
                    bm.giveBook(target, num);
                } catch (NumberFormatException e) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "Use: /hollow book <1-6|all> [player]");
                }
            }
            case "reset" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                dm.reset(target);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "dados e tabela Q resetados para " + ChatColor.YELLOW + target.getName());
            }
            case "info" -> {
                sender.sendMessage(PREFIX + ChatColor.GRAY + "niveis configurados:");
                for (int i = 1; i <= 10; i++) {
                    long req = plugin.getConfig().getLong("levels." + i, i * 30L);
                    sender.sendMessage(ChatColor.WHITE + " nv " + i + ChatColor.DARK_GRAY + " » " + ChatColor.YELLOW + req + " min");
                }
            }
            case "reload" -> {
                plugin.reloadConfig();
                am.reloadSettings();
                sender.sendMessage(PREFIX + ChatColor.GREEN + "configuracao recarregada.");
            }
            default -> sendHelp(sender, 1);
        }
        return true;
    }

    private void handleFakeJoin(CommandSender sender, String[] args) {
        String action = (args.length >= 2) ? args[1].toLowerCase() : "entrou";
        String targetName = (args.length >= 3) ? args[2] : "all";

        String glitchedName = ChatColor.YELLOW + "" + ChatColor.MAGIC + "##############" + ChatColor.RESET + ChatColor.YELLOW;
        String joinLine = glitchedName + " entrou no mundo";
        String quitLine = glitchedName + " saiu do mundo";

        List<Player> recipients = new ArrayList<>();
        if (targetName.equalsIgnoreCase("all")) {
            recipients.addAll(Bukkit.getOnlinePlayers());
        } else {
            Player exact = Bukkit.getPlayerExact(targetName);
            if (exact == null) {
                sender.sendMessage(PREFIX + ChatColor.RED + "jogador nao encontrado: " + targetName);
                return;
            }
            recipients.add(exact);
        }

        switch (action) {
            case "entrou", "join" -> {
                for (Player p : recipients) p.sendMessage(joinLine);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "mensagem bugada de ENTRADA enviada.");
            }
            case "saiu", "quit", "leave" -> {
                for (Player p : recipients) p.sendMessage(quitLine);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "mensagem bugada de SAIDA enviada.");
            }
            case "ciclo", "cycle" -> {
                for (Player p : recipients) p.sendMessage(joinLine);
                sender.sendMessage(PREFIX + ChatColor.GREEN + "ciclo iniciado (sai em 8 segundos).");
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    for (Player p : recipients) {
                        if (p.isOnline()) p.sendMessage(quitLine);
                    }
                }, 160L);
            }
            default -> sender.sendMessage(PREFIX + ChatColor.RED + "Use: /hollow fakejoin <entrou|saiu|ciclo> [player|all]");
        }
    }

    private void sendHelp(CommandSender sender, int page) {
        sender.sendMessage(ChatColor.DARK_GRAY + "----------------------------------------");
        if (page == 2) {
            sender.sendMessage(PREFIX + ChatColor.WHITE + "Ajuda (2/2) — 14 Vestigios & Mapa Mental:");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow event <player> <tipo>" + ChatColor.GRAY + ":");
            sender.sendMessage(ChatColor.DARK_GRAY + "   watcher | window_peek | tunnel | mimic_mine");
            sender.sendMessage(ChatColor.DARK_GRAY + "   trees | pyramid | torches | footsteps | door");
            sender.sendMessage(ChatColor.DARK_GRAY + "   chest_swap | furnace_ash | sign_trace | crop_trample | animals");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow map [player]" + ChatColor.GRAY + " — mostra locais memorizados pela IA");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow info | reload | reset [player]");
        } else {
            sender.sendMessage(PREFIX + ChatColor.WHITE + "Ajuda (1/2) — Comandos Principais:");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow fakejoin <entrou|saiu|ciclo> [player|all]" + ChatColor.GRAY + " — mensagem bugada");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow ai [player]" + ChatColor.GRAY + " — perfil psicologico & tabela Q");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow book <1-6|all> [player]" + ChatColor.GRAY + " — entrega os cadernos");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow status [player]" + ChatColor.GRAY + " — nivel, tempo e eficacia");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow level <player> <0-10>" + ChatColor.GRAY + " — ajusta o nivel");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow addtime <player> <min>" + ChatColor.GRAY + " — adiciona minutos");
            sender.sendMessage(ChatColor.YELLOW + "  /hollow force <player> [1-10]" + ChatColor.GRAY + " — IA executa vestigio agora");
            sender.sendMessage(ChatColor.GRAY + "  Use " + ChatColor.WHITE + "/hollow help 2" + ChatColor.GRAY + " para ver todos os 14 vestigios.");
        }
        sender.sendMessage(ChatColor.DARK_GRAY + "----------------------------------------");
    }

    private String formatLoc(Location loc) {
        if (loc == null || loc.getWorld() == null) return "nao detectado";
        return loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();
    }

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            Player p = Bukkit.getPlayerExact(args[index]);
            if (p == null) {
                sender.sendMessage(PREFIX + ChatColor.RED + "nao encontrado: " + args[index]);
            }
            return p;
        }
        if (sender instanceof Player p) {
            return p;
        }
        sender.sendMessage(PREFIX + ChatColor.RED + "especifique jogador");
        return null;
    }

    private int parseLevel(String raw, int fallback) {
        try {
            int val = Integer.parseInt(raw);
            return Math.max(1, Math.min(10, val));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("help", "fakejoin", "ai", "map", "book", "status", "list", "level", "addtime", "force", "event", "reset", "info", "reload"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "help" -> out.addAll(List.of("1", "2"));
                case "fakejoin", "glitch" -> out.addAll(List.of("entrou", "saiu", "ciclo"));
                case "book" -> out.addAll(List.of("1", "2", "3", "4", "5", "6", "all"));
                default -> {
                    for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                }
            }
        } else if (args.length == 3) {
            switch (args[0].toLowerCase()) {
                case "level" -> {
                    for (int i = 0; i <= 10; i++) out.add(String.valueOf(i));
                }
                case "event" -> out.addAll(HollowAction.allIds());
                case "fakejoin", "glitch" -> {
                    out.add("all");
                    for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                }
                case "book" -> {
                    for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                }
            }
        }
        return out;
    }
}
