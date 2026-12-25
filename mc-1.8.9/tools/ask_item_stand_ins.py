#!/usr/bin/env python3
"""Writes item_stand_ins.txt: the 1.8 item a 1.8 client is sent for every newer item that is no block.

ViaVersion's own mapping files leave some of them out (copper armor, spears), so this asks the real
thing: it joins IONPlugins' ModernBlocksTestServer, which runs behind ViaProxy, as a bare 1.8 client
that says hello like ION Client does, takes each item from the creative inventory and notes what the
server puts into the slot. Items the server does not have are left out and listed.

Usage: ask_item_stand_ins.py <port of the server> <IONPlugins checkout> <26.3 client jar>
"""
import io
import json
import pathlib
import socket
import struct
import sys
import time
import zipfile
import zlib

SLOT = 40
PATIENCE = 0.7


def varint(value):
    out = b""
    while value > 127:
        out += bytes([value & 127 | 128])
        value >>= 7
    return out + bytes([value])


def string(text):
    return varint(len(text.encode())) + text.encode()


def read_varint(read):
    value = 0
    for shift in range(0, 35, 7):
        byte = read(1)[0]
        value |= (byte & 127) << shift
        if byte < 128:
            return value
    raise ValueError("bad VarInt")


def read_nbt(f, kind):
    def number(form):
        return struct.unpack(">" + form, f.read(struct.calcsize(form)))[0]

    if kind < 7:
        return number("bhiqfd"[kind - 1])
    if kind == 7:
        return f.read(number("i"))
    if kind == 8:
        return f.read(number("H")).decode()
    if kind == 9:
        inner = number("b")
        return [read_nbt(f, inner) for _ in range(number("i"))]
    if kind == 11:
        return [number("i") for _ in range(number("i"))]
    compound = {}
    while inner := number("b"):
        name = read_nbt(f, 8)
        compound[name] = read_nbt(f, inner)
    return compound


class Connection:
    def __init__(self, port):
        self.socket = socket.create_connection(("127.0.0.1", port))
        self.socket.settimeout(PATIENCE)
        self.buffer = b""
        self.compressed = False

    def send(self, packet, body):
        data = varint(packet) + body
        if self.compressed:
            data = varint(0) + data
        self.socket.sendall(varint(len(data)) + data)

    def message(self, channel, body):
        self.send(0x17, string(channel) + body)

    def receive(self):
        """The next packet as its id and body, or None when nothing comes for a while."""
        while True:
            at = [0]

            def take(count):
                if at[0] + count > len(self.buffer):
                    raise IndexError
                at[0] += count
                return self.buffer[at[0] - count:at[0]]

            try:
                body = take(read_varint(take))
            except IndexError:
                try:
                    more = self.socket.recv(65536)
                except TimeoutError:
                    return None
                if not more:
                    raise SystemExit("the server closed the connection")
                self.buffer += more
                continue
            self.buffer = self.buffer[at[0]:]
            f = io.BytesIO(body)
            if self.compressed and read_varint(f.read):
                f = io.BytesIO(zlib.decompress(f.read()))
            return read_varint(f.read), f


def join(port):
    net = Connection(port)
    net.send(0, varint(47) + string("127.0.0.1") + struct.pack(">H", port) + varint(2))
    net.send(0, string("StandIns"))
    ready = None
    while ready is None or time.time() < ready:
        received = net.receive()
        if received is None:
            continue
        packet, f = received
        if ready is None and packet == 3 and not net.compressed:
            read_varint(f.read)
            net.compressed = True
        elif packet == 0x01:
            net.message("REGISTER", b"ionclient:blocks\0ionclient:hello")
            # Format 1, any version, and the capability to draw modern blocks.
            net.message("ionclient:hello", varint(1) + string("0") + varint(1 << 3))
        elif packet == 0x08:
            net.send(0x06, f.read(32) + b"\1")
            ready = ready or time.time() + 2
        elif packet == 0x00 and ready:
            net.send(0x00, f.read())
    return net


def ask(net, name):
    net.message("ionclient:blocks", varint(0) + struct.pack(">h", SLOT) + string("minecraft:" + name))
    net.send(0x10, struct.pack(">hhbhb", SLOT, 1, 1, 0, 0))
    deadline = time.time() + PATIENCE
    while time.time() < deadline:
        received = net.receive()
        if received is None:
            break
        packet, f = received
        if packet == 0x00:
            net.send(0x00, f.read())
        elif packet == 0x2F:
            _, slot, item = struct.unpack(">bhh", f.read(5))
            if slot == SLOT and item >= 0:
                _, data = struct.unpack(">bh", f.read(3))
                if f.read(1) != b"\0":
                    read_nbt(f, 8)
                    if read_nbt(f, 10).get("ionBlock") == "minecraft:" + name:
                        return item, data
    return None


def main(port, plugins, client_jar):
    versions = pathlib.Path(plugins, "core/utilities/src/main/resources/item_versions.json")
    released = json.loads(versions.read_text())["items"]
    files = set(zipfile.ZipFile(client_jar).namelist())
    names = sorted(name for name in (key.split(":")[-1] for key, since in released.items() if since != "1.8")
                   if f"assets/minecraft/items/{name}.json" in files
                   and (f"assets/minecraft/blockstates/{name}.json" not in files or name == "glow_item_frame"))
    net = join(int(port))
    rows, missing = [], []
    for name in names:
        answer = ask(net, name)
        if answer:
            rows.append(f"{name} {answer[0]} {answer[1]}")
        else:
            missing.append(name)
    pathlib.Path(__file__).with_name("item_stand_ins.txt").write_text(
        "# tools/ask_item_stand_ins.py: item, 1.8 item id and data ViaVersion shows for it\n" + "\n".join(rows) + "\n")
    print(len(rows), "items; not on this server:", " ".join(missing))


if __name__ == "__main__":
    main(*sys.argv[1:4])
