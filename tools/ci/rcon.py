#!/usr/bin/env python3
"""Sends commands to the test server: rcon.py "command" ["command" ...]"""
import socket, struct, sys
s = socket.create_connection(("127.0.0.1", 25575), 20)
def packet(i, t, body):
    b = struct.pack("<ii", i, t) + body.encode() + b"\0\0"
    s.sendall(struct.pack("<i", len(b)) + b)
    n = struct.unpack("<i", read(4))[0]
    return read(n)[8:-2].decode("utf-8", "replace")
def read(n):
    b = b""
    while len(b) < n:
        c = s.recv(n - len(b))
        if not c: raise SystemExit("rcon closed")
        b += c
    return b
packet(1, 3, "test")
for c in sys.argv[1:]: print(">", c, "=>", packet(2, 2, c))
