"""Keep the supplied Ordo NBT while masking captured natural underground fill.

The previous worldgen template marks terrain that should blend with the world as
air. New construction, entities, and the supplied surface are otherwise copied
unchanged. Run before replacing the manual-placement template.
"""

import gzip
import struct
import sys
from pathlib import Path


class NbtReader:
    def __init__(self, compressed):
        self.data = bytearray(gzip.decompress(compressed))
        self.offset = 0
        self.state_offsets = []

    def number(self, fmt):
        size = struct.calcsize(">" + fmt)
        value = struct.unpack_from(">" + fmt, self.data, self.offset)[0]
        self.offset += size
        return value

    def string(self):
        length = self.number("H")
        start = self.offset
        self.offset += length
        return self.data[start:self.offset].decode("utf-8")

    def payload(self, tag_type, path=()):
        if tag_type in (1, 2, 3, 4, 5, 6):
            fmt = {1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[tag_type]
            if len(path) == 3 and path[0] == "blocks" and path[2] == "state":
                self.state_offsets.append((path[1], self.offset))
            return self.number(fmt)
        if tag_type == 7:
            length = self.number("i")
            start = self.offset
            self.offset += length
            return bytes(self.data[start:self.offset])
        if tag_type == 8:
            return self.string()
        if tag_type == 9:
            child_type = self.number("b")
            return [self.payload(child_type, path + (index,))
                    for index in range(self.number("i"))]
        if tag_type == 10:
            result = {}
            while child_type := self.number("b"):
                name = self.string()
                result[name] = self.payload(child_type, path + (name,))
            return result
        if tag_type in (11, 12):
            fmt = "i" if tag_type == 11 else "q"
            return [self.number(fmt) for _ in range(self.number("i"))]
        raise ValueError(f"Unsupported NBT tag type: {tag_type}")

    def read(self):
        tag_type = self.number("b")
        self.string()  # Root tag name.
        result = self.payload(tag_type)
        if self.offset != len(self.data):
            raise ValueError("Trailing NBT data")
        return result


def main(source, previous, destination):
    new_reader = NbtReader(Path(source).read_bytes())
    new = new_reader.read()
    old_reader = NbtReader(Path(previous).read_bytes())
    old = old_reader.read()
    if new["size"] != old["size"] or new["size"] != [27, 21, 27]:
        raise ValueError("Ordo dimensions changed; review terrain mask before updating")

    old_blocks = {tuple(block["pos"]): old["palette"][block["state"]]["Name"]
                  for block in old["blocks"]}
    new_states = new["palette"]
    air = next(index for index, state in enumerate(new_states)
               if state["Name"] == "minecraft:air")
    offsets = dict(new_reader.state_offsets)
    # Keep the solid cap (Y 7..11). Decorative surface water can otherwise
    # descend through the template's air blocks into the underground rooms.
    natural_fill = {"minecraft:stone", "minecraft:dirt", "minecraft:grass_block",
                    "minecraft:podzol"}
    masked = 0
    for index, block in enumerate(new["blocks"]):
        position = tuple(block["pos"])
        if (position[1] < 7 and old_blocks.get(position) == "minecraft:air"
                and new_states[block["state"]]["Name"] in natural_fill):
            struct.pack_into(">i", new_reader.data, offsets[index], air)
            masked += 1

    Path(destination).write_bytes(gzip.compress(new_reader.data, mtime=0))
    print(f"Copied new Ordo construction and entities; masked {masked} terrain cells")


if __name__ == "__main__":
    main(*sys.argv[1:])
