# Fake AWOL Link projector for screenshots. TCP ONLY, bound to 127.0.0.1 (emulators reach it as 10.0.2.2).
# No UDP discovery, so no real phone on the LAN can ever find or reach it.
import socket, threading
Q = {
 "POWR": "1", "INPT": "31", "AVMT": "30", "SINF": "3840*2160p@24Hz 4 2 0 1 2", "PICT": "HDR Theater",
 "PICL": "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode",
 "FANS": "1830 1770 0 0 0 0 0", "TEMP": "29 44 0 0 0 0 0", "LEDS": "0", "INF2": "VisionMaster Max",
 "INF1": "Valerion", "INFO": "Obsidian Black", "NAME": "VisionMaster Max", "SVER": "V0000.01.00E.Q0718 23 OEM01.0.0.0",
 "CLTP": "2", "LASL": "10", "ENBL": "2", "MOTN": "4", "GAMA": "1", "DYTM": "1", "ASPR": "3", "VOLM": "20", "ERST": "000000",
}
def handle(c):
    c.sendall(b"PJLINK 0\r")
    buf = b""
    try:
        while True:
            d = c.recv(1024)
            if not d: break
            buf += d
            while b"\r" in buf:
                line, buf = buf.split(b"\r", 1)
                cmd = line.decode(errors="replace").strip()
                if not cmd.startswith("%") or len(cmd) < 6: continue
                cls, body = cmd[1], cmd[2:]
                name, _, arg = body.partition(" ")
                pre = "%" + cls + name + "="
                import time; print(f"{time.time():.2f} {cmd}", flush=True)
                if name == "SVOL": Q["VOLM"] = str(max(0, min(100, int(Q["VOLM"]) + (1 if arg == "1" else -1))))
                if arg == "?": out = pre + Q.get(name, "ERR1")
                else:
                    if name in Q and name not in ("POWR",): Q[name] = arg
                    elif name == "POWR": Q["POWR"] = arg
                    out = pre + "OK"
                c.sendall((out + "\r").encode())
    except OSError: pass
    finally: c.close()
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", 4352)); s.listen(8)
while True:
    c, a = s.accept(); threading.Thread(target=handle, args=(c,), daemon=True).start()
