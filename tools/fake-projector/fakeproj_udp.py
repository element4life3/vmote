# Fake AWOL Link projector for screenshots. TCP ONLY, bound to 127.0.0.1 (emulators reach it as 10.0.2.2).
# UDP search replies on 127.0.0.1 only too, so no real phone on the LAN can ever find or reach it.
import socket, threading
Q = {
 "POWR": "1", "INPT": "31", "AVMT": "30", "SINF": "0*0p@0Hz 0 255 3 0 0", "PICT": "HDR Theater",
 "PICL": "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode",
 "FANS": "1830 1770 0 0 0 0 0", "TEMP": "29 44 0 0 0 0 0", "LEDS": "0", "INF2": "VisionMaster Max",
 "INF1": "AWOL VISION", "INFO": "Obsidian Black", "NAME": "VisionMaster Max", "SVER": "V0000.01.00E.Q0718 23 OEM01.0.0.0",
 "CLTP": "2", "LASL": "10", "ENBL": "2", "MOTN": "4", "GAMA": "1", "DYTM": "0", "ASPR": "3", "VOLM": "20", "ERST": "000000",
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
                if arg == "?": out = pre + Q.get(name, "ERR1")
                else:
                    if name in Q and name not in ("POWR",): Q[name] = arg
                    out = pre + "OK"
                c.sendall((out + "\r").encode())
    except OSError: pass
    finally: c.close()
def udp():
    u = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); u.bind(("127.0.0.1", 4352))
    while True:
        d, a = u.recvfrom(1024)
        if d.strip() == b"%2SRCH": u.sendto(b"%2ACKN=VisionMaster Max x Valerion Visionmaster\r", a)
threading.Thread(target=udp, daemon=True).start()
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", 4352)); s.listen(8)
while True:
    c, a = s.accept(); threading.Thread(target=handle, args=(c,), daemon=True).start()
