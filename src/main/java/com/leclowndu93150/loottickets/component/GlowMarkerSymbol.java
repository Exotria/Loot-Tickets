package com.leclowndu93150.loottickets.component;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * 40 curated Minecraft wayfinding, caving, hazard, and resource signage symbols
 * laid out in a 10x4 sprite atlas (160x64, each cell 16x16).
 */
public enum GlowMarkerSymbol {
    // Row 0 — Directions (8 cardinal/intercardinal + perspective forward/backward)
    ARROW_UP("arrow_up", "Up", "Direction"),
    ARROW_UP_RIGHT("arrow_up_right", "Up-Right", "Direction"),
    ARROW_RIGHT("arrow_right", "Right", "Direction"),
    ARROW_DOWN_RIGHT("arrow_down_right", "Down-Right", "Direction"),
    ARROW_DOWN("arrow_down", "Down", "Direction"),
    ARROW_DOWN_LEFT("arrow_down_left", "Down-Left", "Direction"),
    ARROW_LEFT("arrow_left", "Left", "Direction"),
    ARROW_UP_LEFT("arrow_up_left", "Up-Left", "Direction"),
    ARROW_FORWARD("arrow_forward", "Forward", "Direction"),
    ARROW_BACKWARD("arrow_backward", "Backward", "Direction"),

    // Row 1 — Wayfinding, Caving & Base Signage (ISO 7001 / NSS caving / trail blazes)
    CHECK("check", "Cleared / Explored", "Wayfinding"),
    CROSS("cross", "Dead End / Stop", "Wayfinding"),
    WARNING("warning", "Hazard / Caution", "Wayfinding"),
    QUESTION("question", "Unexplored / Mystery", "Wayfinding"),
    STAIRS("stairs", "Stairs / Way Out", "Wayfinding"),
    HOUSE("house", "Home / Base", "Wayfinding"),
    TENT("tent", "Camp / Outpost", "Wayfinding"),
    PORTAL("portal", "Portal", "Wayfinding"),
    STAR("star", "Landmark / POI", "Wayfinding"),
    COMPASS("compass", "Hub / Waypoint", "Wayfinding"),

    // Row 2 — Hazards, Mobs & Survival
    CREEPER("creeper", "Creeper / Ambush", "Hazards"),
    SKULL("skull", "Deadly / Boss", "Hazards"),
    SPAWNER("spawner", "Mob Spawner", "Hazards"),
    FIRE("fire", "Lava / Fire", "Hazards"),
    WATER("water", "Water / Flooded", "Hazards"),
    SWORD("sword", "Combat / Dungeon", "Hazards"),
    SHIELD("shield", "Safe Zone", "Hazards"),
    HEART("heart", "Healing / Rest", "Hazards"),
    EYE("eye", "Watch Out / Warden", "Hazards"),
    BED("bed", "Bed / Respawn", "Hazards"),

    // Row 3 — Loot, Mining & Utility
    TREASURE("treasure", "Treasure Chest", "Resources"),
    DIAMOND("diamond", "Diamond / Ore", "Resources"),
    PICKAXE("pickaxe", "Dig / Mine Here", "Resources"),
    MINECART("minecart", "Rail / Mineshaft", "Resources"),
    KEY("key", "Vault / Trial Key", "Resources"),
    EMERALD("emerald", "Trading / Village", "Resources"),
    FOOD("food", "Food / Apple", "Resources"),
    CRAFTING("crafting", "Crafting / Workshop", "Resources"),
    TORCH("torch", "Light / Path", "Resources"),
    SPLOTCH("splotch", "Classic Splotch", "Resources");

    public static final int ATLAS_COLS = 10;
    public static final int ATLAS_ROWS = 4;
    public static final int CELL_SIZE = 16;
    public static final int ATLAS_WIDTH = ATLAS_COLS * CELL_SIZE;
    public static final int ATLAS_HEIGHT = ATLAS_ROWS * CELL_SIZE;

    private static final Map<String, GlowMarkerSymbol> BY_ID = new HashMap<>();

    static {
        for (GlowMarkerSymbol symbol : values()) {
            BY_ID.put(symbol.id, symbol);
        }
        // Legacy alias in case an old save referenced "anvil"
        BY_ID.put("anvil", CRAFTING);
    }

    private final String id;
    private final String displayName;
    private final String category;

    GlowMarkerSymbol(String id, String displayName, String category) {
        this.id = id;
        this.displayName = displayName;
        this.category = category;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCategory() {
        return category;
    }

    public int getCol() {
        return ordinal() % ATLAS_COLS;
    }

    public int getRow() {
        return ordinal() / ATLAS_COLS;
    }

    public int getTexX() {
        return getCol() * CELL_SIZE;
    }

    public int getTexY() {
        return getRow() * CELL_SIZE;
    }

    public float getU0() {
        return (float) getTexX() / ATLAS_WIDTH;
    }

    public float getV0() {
        return (float) getTexY() / ATLAS_HEIGHT;
    }

    public float getU1() {
        return (float) (getTexX() + CELL_SIZE) / ATLAS_WIDTH;
    }

    public float getV1() {
        return (float) (getTexY() + CELL_SIZE) / ATLAS_HEIGHT;
    }

    @Nullable
    public static GlowMarkerSymbol byIdOrNull(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        return BY_ID.get(id);
    }

    public static GlowMarkerSymbol byId(String id) {
        GlowMarkerSymbol found = byIdOrNull(id);
        return found != null ? found : ARROW_FORWARD;
    }
}
