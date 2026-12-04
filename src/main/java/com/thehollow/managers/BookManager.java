package com.thehollow.managers;

import net.kyori.adventure.text.Component;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.List;
import java.util.Map;

public class BookManager {

    public ItemStack createBook(int number) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta == null) {
            return book;
        }

        int clamped = Math.max(1, Math.min(6, number));
        meta.setCustomModelData(7000 + clamped);

        switch (clamped) {
            case 1 -> {
                meta.setTitle("Caderno I — Caverna");
                meta.setAuthor("Desconhecido");
                meta.pages(List.of(
                    Component.text("Dia 4.\n\nEu jurava que tinha colocado quatro tochas nesse corredor antes de descer.\n\nSo restaram duas."),
                    Component.text("Quando parei de bater a picareta, ouvi dois passos na pedra atras de mim e depois silencio.")
                ));
            }
            case 2 -> {
                meta.setTitle("Caderno II — Galeria 2x2");
                meta.setAuthor("Desconhecido");
                meta.pages(List.of(
                    Component.text("Dia 11.\n\nOuvi batidas abafadas de picareta do outro lado da parede na camada 22.\n\nQuando quebrei a pedra, havia um tunel 2x2 com uma tocha de redstone."),
                    Component.text("Ninguem mais entrou nesse mundo alem de mim.")
                ));
            }
            case 3 -> {
                meta.setTitle("Caderno III — Bosque");
                meta.setAuthor("...");
                meta.pages(List.of(
                    Component.text("Dia 18.\n\nVoltei da mineracao e tres carvalhos perto da colina estavam completamente sem folhas.\n\nOs troncos continuavam intactos."),
                    Component.text("Na beira da agua havia uma piramide pequena feita de areia.")
                ));
            }
            case 4 -> {
                meta.setTitle("Caderno IV — Base");
                meta.setAuthor("...");
                meta.pages(List.of(
                    Component.text("Dia 23.\n\nVoltei para casa e a fornalha estava terminando de queimar um graveto.\n\nNo meu bau principal, minha picareta estava dois slots para o lado."),
                    Component.text("Nada foi roubado. Ele so queria mostrar que entrou.")
                ));
            }
            case 5 -> {
                meta.setTitle("Caderno V — Vidro");
                meta.setAuthor("...");
                meta.pages(List.of(
                    Component.text("Dia 27.\n\nEra madrugada e eu estava organizando itens perto da janela.\n\nTinha alguem parado do lado de fora olhando pelo vidro."),
                    Component.text("Quando virei a mira, o gramado estava vazio.")
                ));
            }
            case 6 -> {
                meta.setTitle("Caderno VI — Neblina");
                meta.setAuthor("...");
                meta.pages(List.of(
                    Component.text("Dia 34.\n\nEle ja decorou o caminho entre a minha mina e a minha porta.\n\nNao ataca e nao faz barulho."),
                    Component.text("Ele so observa ate aprender o que faz voce olhar para tras.")
                ));
            }
        }

        book.setItemMeta(meta);
        return book;
    }

    public void giveBook(Player p, int number) {
        int clamped = Math.max(1, Math.min(6, number));
        ItemStack book = createBook(clamped);
        Map<Integer, ItemStack> leftover = p.getInventory().addItem(book);
        for (ItemStack item : leftover.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), item);
        }
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.85f, 0.85f);
        p.sendMessage(ChatColor.DARK_GRAY + "[" + ChatColor.GRAY + "H" + ChatColor.DARK_GRAY + "] "
            + ChatColor.GRAY + "Voce encontrou o " + ChatColor.WHITE + "Caderno " + clamped + ChatColor.GRAY + ".");
    }

    public void giveAllBooks(Player p) {
        for (int i = 1; i <= 6; i++) {
            giveBook(p, i);
        }
    }
}
