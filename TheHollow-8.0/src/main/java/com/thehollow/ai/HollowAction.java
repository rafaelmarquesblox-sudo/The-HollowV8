package com.thehollow.ai;

import java.util.Arrays;
import java.util.List;

public enum HollowAction {
    FOOTSTEPS("footsteps", 1, false, "Passos baixos atras no chao real"),
    TORCHES("torches", 1, true, "Remove 1-2 tochas fora de visao"),
    DOOR("door", 2, true, "Abre/fecha porta da base de costas"),
    MIMIC_MINE("mimic_mine", 2, false, "Eco de picareta atras da parede"),
    TUNNEL("tunnel", 2, true, "Galeria 2x2 com tocha de redstone"),
    ANIMALS("animals", 3, false, "Animais param e olham a floresta"),
    TREES("trees", 3, true, "Remove folhas de arvores a distancia"),
    SIGN_TRACE("sign_trace", 3, true, "Deixa placa envelhecida na trilha"),
    CROP_TRAMPLE("crop_trample", 3, true, "Pegadas na plantacao ou trilha"),
    PYRAMID("pyramid", 4, true, "Pequena piramide 3x3 na areia"),
    CHEST_SWAP("chest_swap", 4, true, "Troca 2 itens de slot no bau"),
    FURNACE_ASH("furnace_ash", 4, true, "Acende fornalha da base com graveto"),
    WINDOW_PEEK("window_peek", 5, false, "Vulto do lado de fora da janela"),
    WATCHER("watcher", 5, false, "Silhueta longe que some ao olhar");

    private final String id;
    private final int minLevel;
    private final boolean modifiesWorld;
    private final String description;

    HollowAction(String id, int minLevel, boolean modifiesWorld, String description) {
        this.id = id;
        this.minLevel = minLevel;
        this.modifiesWorld = modifiesWorld;
        this.description = description;
    }

    public String getId() { return id; }
    public int getMinLevel() { return minLevel; }
    public boolean isWorldModification() { return modifiesWorld; }
    public String getDescription() { return description; }

    public static HollowAction fromId(String raw) {
        for (HollowAction a : values()) {
            if (a.id.equalsIgnoreCase(raw)) {
                return a;
            }
        }
        return null;
    }

    public static List<String> allIds() {
        return Arrays.stream(values()).map(HollowAction::getId).toList();
    }
}
