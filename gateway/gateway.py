"""TLS gateway: relays connections by server name (SNI), without decrypting them.

The hosts of the allowlist resolve to this gateway in the agent's container. It gives two things:
 - web closed: the agent's network has no other way out, so other hosts are unreachable;
 - both series: bytes received per second from package hosts, from which download time is computed.

Prints one JSON object per second with traffic, and one per refused connection.
"""
import asyncio
import collections
import json
import os
import time

ALLOWED = set(os.environ["ALLOWED_HOSTS"].split(","))
PORT = int(os.environ.get("PORT", "443"))
traffic = collections.defaultdict(int)


def sni(rec):
    """Server name of a TLS ClientHello, or None."""
    try:
        if rec[0] != 22 or rec[5] != 1:
            return None
        p = 5 + 4 + 2 + 32
        p += 1 + rec[p]
        p += 2 + int.from_bytes(rec[p:p + 2], "big")
        p += 1 + rec[p]
        end = p + 2 + int.from_bytes(rec[p:p + 2], "big")
        p += 2
        while p + 4 <= end:
            kind, size = int.from_bytes(rec[p:p + 2], "big"), int.from_bytes(rec[p + 2:p + 4], "big")
            p += 4
            if kind == 0:
                n = int.from_bytes(rec[p + 3:p + 5], "big")
                return rec[p + 5:p + 5 + n].decode("ascii").lower()
            p += size
    except (IndexError, UnicodeDecodeError):
        pass
    return None


async def pump(reader, writer, host=None):
    try:
        while data := await reader.read(65536):
            if host:
                traffic[(int(time.time()), host)] += len(data)
            writer.write(data)
            await writer.drain()
        if writer.can_write_eof():
            writer.write_eof()
    except (ConnectionError, OSError):
        writer.close()


async def handle(reader, writer):
    up = None
    try:
        head = await asyncio.wait_for(reader.readexactly(5), 15)
        rec = head + await asyncio.wait_for(reader.readexactly(int.from_bytes(head[3:5], "big")), 15)
        host = sni(rec)
        if host not in ALLOWED:
            print(json.dumps({"t": int(time.time()), "refused": host}), flush=True)
            return
        up_reader, up = await asyncio.open_connection(host, 443)
        up.write(rec)
        await up.drain()
        await asyncio.gather(pump(reader, up), pump(up_reader, writer, host))
    except (asyncio.TimeoutError, asyncio.IncompleteReadError, ConnectionError, OSError):
        pass
    finally:
        for w in (up, writer):
            if w:
                w.close()


def flush(before):
    for key in sorted(k for k in list(traffic) if k[0] < before):
        print(json.dumps({"t": key[0], "host": key[1], "bytes": traffic.pop(key)}), flush=True)


async def main():
    server = await asyncio.start_server(handle, "0.0.0.0", PORT)
    print(json.dumps({"ready": True}), flush=True)
    async with server:
        while True:
            await asyncio.sleep(1)
            flush(int(time.time()))


asyncio.run(main())
