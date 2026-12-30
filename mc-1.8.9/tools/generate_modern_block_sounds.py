#!/usr/bin/env python3
"""Writes sounds.txt in mc-1.8.9/src/main/resources/assets/ionclient/modern_blocks/.

What each block sounds like when it is broken, placed and hit in the modern game, and which of Mojang's
asset files those sounds are. Blocks and their sound types come from the Minestom data jar, the sounds
from the asset index of the Minecraft version, which is downloaded from Mojang. The blocks 1.8 has too are
listed as well; the client only asks for the others.

Usage: generate_modern_block_sounds.py <Minecraft version> <Minestom data jar>
"""
import json
import pathlib
import sys
import urllib.request
import zipfile

VERSIONS = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
OBJECTS = "https://resources.download.minecraft.net/"
FOLDER = pathlib.Path(__file__).parent.parent / "src/main/resources/assets/ionclient/modern_blocks"
SILENCE = "intentionally_empty"
# Played by the block's own code instead of its sound type, at volume and pitch 1. The client plays every
# placing sound at 0.8 times the pitch, which the second number makes up for.
OWN_PLACE = {"dried_ghast": ("block.dried_ghast.place", 1.25)}


def fetch(url):
    with urllib.request.urlopen(url, timeout=30) as response:
        return json.load(response)


def path(name):
    return name.removeprefix("minecraft:")


def main():
    version, minestom = sys.argv[1:]
    entry = next(v for v in fetch(VERSIONS)["versions"] if v["id"] == version)
    objects = fetch(fetch(entry["url"])["assetIndex"]["url"])["objects"]
    digest = objects["minecraft/sounds.json"]["hash"]
    events = fetch(f"{OBJECTS}{digest[:2]}/{digest}")
    with zipfile.ZipFile(minestom) as jar:
        blocks = json.loads(jar.read("net/minestom/data/block.json"))
        types = json.loads(jar.read("net/minestom/data/block_sound_type.json"))

    by_type = {}
    for block, data in blocks.items():
        by_type.setdefault(path(data["soundType"]), []).append(path(block))

    out = [f"# tools/generate_modern_block_sounds.py, Minecraft {version}",
           "# type <name> <volume> <pitch> <break> <place> <hit> <blocks>",
           "# event <name> <file>[*<volume>*<pitch>]...",
           "# file <name> <sha1> <size>"]
    used = set()
    for name, members in sorted(by_type.items()):
        kind = types["minecraft:" + name]
        sounds = [path(kind[key]) for key in ("breakSound", "placeSound", "hitSound")]
        if name in OWN_PLACE:
            sounds[1] = OWN_PLACE[name][0]
        if set(sounds) == {SILENCE}:
            continue
        used.update(sound for sound in sounds if sound != SILENCE)
        out.append(f"type {name} {kind['volume']} {kind['pitch']} {' '.join(sounds)} {','.join(members)}")
    files = set()
    raised = dict(OWN_PLACE.values())
    for event in sorted(used):
        choices = []
        for sound in events[event]["sounds"]:
            sound = sound if isinstance(sound, dict) else {"name": sound}
            unknown = sound.keys() - {"name", "volume", "pitch"}
            if unknown:
                sys.exit(f"{event} has {unknown}, which the client does not read")
            name = path(sound["name"])
            files.add(name)
            volume, pitch = sound.get("volume", 1), sound.get("pitch", 1) * raised.get(event, 1)
            choices.append(name if volume == pitch == 1 else f"{name}*{volume}*{pitch}")
        out.append(f"event {event} {' '.join(choices)}")
    for name in sorted(files):
        asset = objects[f"minecraft/sounds/{name}.ogg"]
        out.append(f"file {name} {asset['hash']} {asset['size']}")
    (FOLDER / "sounds.txt").write_text("\n".join(out) + "\n")
    print(f"{len(used)} sounds, {len(files)} files, {sum(objects[f'minecraft/sounds/{n}.ogg']['size'] for n in files)} bytes")


main()
