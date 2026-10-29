# Fake projector

Stand-ins for a Valerion projector, for screenshots and testing VMote in the Android emulator or
the iOS Simulator without the real one. Each answers AWOL Link queries on TCP port 4352, bound to
127.0.0.1 only, so no real phone on the network can find or reach it.

| Script | Pretends to be |
|---|---|
| `fakeproj.py` | A Visionmaster Max playing 4K HDR (HDR Theater, volume 20) |
| `fakeproj_idle.py` | The same projector on, with no signal (nothing playing) |
| `fakeproj_udp.py` | `fakeproj.py` that also answers the network search, on 127.0.0.1 only |

Run one with `python3 tools/fake-projector/fakeproj.py`.

- **Android emulator:** connect to `10.0.2.2` ("Know the IP address?").
- **iOS Simulator:** launch with `SIMCTL_CHILD_VMOTE_TEST_IP=127.0.0.1` set, or enter `127.0.0.1`.

**Stop it when you're done** (and quit the Simulator's VMote): the real projector allows one
connection at a time, and a VMote left connected to the fake one will not reach the real one.
