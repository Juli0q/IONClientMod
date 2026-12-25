#!/usr/bin/env python3
"""Writes items.txt and states.txt in mc-1.8.9/src/main/resources/assets/ionclient/modern_blocks/.

The list behind the 26.3 side of the creative inventory's block lever: every item newer than 1.8, in
the game's own order, with the creative tab it goes on and the 1.8 item that stands in for it in the
player's hand, which is what ViaVersion shows. For blocks IONPlugins has a table of that; for the other
items it is item_stand_ins.txt, written by ask_item_stand_ins.py.

states.txt lists the properties of every block newer than 1.8 with their values, the default first. The
client guesses with it how a block will stand that the player just placed.

Usage: generate_modern_block_items.py <IONPlugins checkout> <26.3 client jar> <Minestom data jar>
"""
import json
import pathlib
import re
import sys
import zipfile

# Blocks whose 1.8 item has another id than the block.
ITEM_OF_BLOCK = {
    26: 355, 43: 44, 55: 331, 59: 295, 63: 323, 64: 324, 68: 323, 71: 330, 74: 73, 75: 76, 83: 338, 92: 354,
    93: 356, 94: 356, 104: 361, 105: 362, 115: 372, 117: 379, 118: 380, 124: 123, 125: 126, 127: 351, 132: 287,
    140: 390, 141: 391, 142: 392, 144: 397, 149: 404, 150: 404, 176: 425, 177: 425, 178: 151, 181: 182,
    193: 427, 194: 428, 195: 429, 196: 430, 197: 431,
}
# Which bits of the block's data its item keeps; everything else is orientation and the like.
ITEM_DATA = {
    1: 7, 3: 3, 5: 7, 6: 7, 12: 1, 17: 3, 18: 3, 19: 1, 24: 3, 31: 3, 35: 15, 38: 15, 44: 7, 95: 15, 97: 7, 98: 3,
    126: 7, 139: 1, 155: 3, 159: 15, 160: 15, 161: 1, 162: 1, 168: 3, 171: 15, 175: 7, 179: 3,
}
# Never an item in 1.8, or nothing to hold.
NO_ITEM = {0, 8, 9, 10, 11, 34, 36, 51, 62, 90, 119}

REDSTONE = re.compile(r"(_button|_pressure_plate|_door|_trapdoor|_fence_gate|copper_bulb|lightning_rod|sculk_sensor)$"
                      r"|^(observer|target|crafter)$")
DECORATION = re.compile(
    r"(_fence|_wall|_carpet|candle|lantern|_chain|_sign|_banner|_bed|_head|_skull|coral|coral_fan|_leaves|_sapling|"
    r"_shulker_box|_chest|_roots|_fungus|_vines|_shelf|_bars|_table|_mushroom|_golem_statue|grate|_bud|_cluster|"
    r"torch|campfire|_tulip|bush|_grass|_petals|_eyeblossom|dripleaf|propagule|froglight)$"
    r"|^(chain|shulker_box|barrel|bell|loom|lectern|smoker|blast_furnace|stonecutter|composter|beehive|bee_nest|"
    r"conduit|scaffolding|end_rod|chorus_plant|chorus_flower|cornflower|lily_of_the_valley|wither_rose|torchflower|"
    r"pitcher_plant|bamboo|kelp|seagrass|sea_pickle|turtle_egg|sniffer_egg|frogspawn|glow_lichen|sculk_vein|azalea|"
    r"flowering_azalea|spore_blossom|moss_carpet|pale_moss_carpet|pale_hanging_moss|hanging_roots|nether_sprouts|"
    r"pointed_dripstone|decorated_pot|respawn_anchor|lodestone|wildflowers|leaf_litter|cactus_flower|dried_ghast|"
    r"resin_clump|heavy_core|creaking_heart|trial_spawner|vault|suspicious_sand|suspicious_gravel)$")

# Items that are no blocks; the first match counts.
ITEM_TABS = [(tab, re.compile(pattern)) for tab, pattern in (
    ("misc", r"_(horse|nautilus)_armor$|^wolf_armor$|_spawn_egg$|^music_disc_|_bucket$|_banner_pattern$|_map$|_template$"
             r"|trial_key$|bundle$|_egg$"),
    ("combat", r"_(helmet|chestplate|leggings|boots|sword|spear)$|_arrow$"
               r"|^(mace|trident|shield|crossbow|totem_of_undying|wind_charge)$"),
    ("tools", r"_(axe|pickaxe|shovel|hoe)$|^(brush|spyglass|recovery_compass|goat_horn)$"),
    ("transportation", r"_(boat|raft|harness)$|^(elytra|warped_fungus_on_a_stick)$"),
    ("food", r"^(beetroot|beetroot_soup|suspicious_stew|chorus_fruit|dried_kelp|honey_bottle)$|_berries$"),
    ("brewing", r"^(dragon_breath|lingering_potion|ominous_bottle|phantom_membrane)$"),
    ("decorations", r"_cushion$|^(end_crystal|glow_item_frame)$"),
    ("materials", ""),
)]
# In no creative tab of the modern game either.
NOT_LISTED = {"debug_stick", "knowledge_book"}
# For items newer than the server item_stand_ins.txt was asked from.
NEWER_STAND_INS = [(re.compile(r"_map$"), "358 0"), (re.compile(r"_boat$"), "333 0"), (re.compile(r""), "339 0")]


def item_row(name, stand_ins):
    tab = next(tab for tab, pattern in ITEM_TABS if pattern.search(name))
    held = stand_ins.get(name) or next(held for pattern, held in NEWER_STAND_INS if pattern.search(name))
    return f"{name} {tab} {held}"


def main(plugins, client_jar, data_jar):
    plugins = pathlib.Path(plugins)
    released = json.loads((plugins / "core/utilities/src/main/resources/item_versions.json").read_text())["items"]
    common = plugins / "minestom/MinestomConversion-common/src/main/resources"
    via = json.loads((common / "via_legacy_view.json").read_text())
    client = zipfile.ZipFile(client_jar)
    names = set(client.namelist())
    with zipfile.ZipFile(data_jar) as data:
        entry = next(n for n in data.namelist() if re.search(r"(^|/)(item|items|material)\.json$", n))
        registry = json.loads(data.read(entry))
        entry = next(n for n in data.namelist() if re.search(r"(^|/)blocks?\.json$", n))
        blocks = json.loads(data.read(entry))
    # What the client jar has and the server's registry does not is newer than the server: kept, and
    # marked with the client jar's protocol, so it is offered once a server says it runs that version.
    order = sorted(registry, key=lambda key: registry[key]["id"])
    newer = sorted(key for key in released if key not in registry)
    protocol = json.loads(client.read("version.json"))["protocol_version"]

    lines = pathlib.Path(__file__).with_name("item_stand_ins.txt").read_text().splitlines()
    stand_ins = dict(line.split(" ", 1) for line in lines if not line.startswith("#"))

    rows = []
    for key in order + newer:
        name = key.split(":")[-1]
        if released.get("minecraft:" + name) in (None, "1.8") or name in NOT_LISTED:
            continue
        if f"assets/minecraft/items/{name}.json" not in names:
            continue
        since = f" {protocol}" if key in newer else ""
        # The glow item frame has a block model but is an entity.
        if f"assets/minecraft/blockstates/{name}.json" not in names or name == "glow_item_frame":
            rows.append(item_row(name, stand_ins) + since)
            continue
        shown = via.get(name, "1:0")
        block, data = map(int, (shown if isinstance(shown, str) else shown["*"]).split(":"))
        if block in NO_ITEM:
            block, data = 1, 0
        item = ITEM_OF_BLOCK.get(block, block)
        data = data & ITEM_DATA.get(item, 0)
        tab = "redstone" if REDSTONE.search(name) else "decorations" if DECORATION.search(name) else "buildingBlocks"
        rows.append(f"{name} {tab} {item} {data}" + since)
    out = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/ionclient/modern_blocks/items.txt"
    out.write_text("# tools/generate_modern_block_items.py: item, creative tab, 1.8 item id and data held in its place,\n"
                   "# and the protocol version a server needs for it when that is newer than 26.2\n"
                   + "\n".join(rows) + "\n")
    print(len(rows), "items")

    states = []
    for key, block in sorted(blocks.items()):
        name = key.split(":")[-1]
        if name not in via or not block.get("properties"):
            continue
        default = next(state for state, of in block["states"].items() if of["stateId"] == block["defaultStateId"])
        chosen = dict(pair.split("=") for pair in default.strip("[]").split(","))
        states.append(name + "".join(
            f" {prop}={','.join([chosen[prop]] + [value for value in values if value != chosen[prop]])}"
            for prop, values in sorted(block["properties"].items())))
    out.with_name("states.txt").write_text(
        "# tools/generate_modern_block_items.py: block, its properties with their values, the default first\n"
        + "\n".join(states) + "\n")
    print(len(states), "blocks with properties")


if __name__ == "__main__":
    main(*sys.argv[1:4])
