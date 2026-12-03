# Fake projector

Small Python scripts that stand in for a Valerion projector. They answer AWOL Link commands the
way a VisionMaster Max does, so you can build and test a remote, an integration or a driver
without a projector in the room. VMote's own screenshots and tests use them.

They need Python 3 and nothing else.

| Script | Pretends to be |
|---|---|
| `fakeproj.py` | A VisionMaster Max playing a 4K HDR10 movie with Dolby Atmos (HDR Theater mode, volume 20) |
| `fakeproj_idle.py` | The same projector, on, with nothing playing |
| `fakeproj_udp.py` | `fakeproj.py` that also answers the network search |

## Running one

```sh
python3 tools/fake-projector/fakeproj.py
```

It listens on TCP port 4352 and prints each command it receives. Stop it with Ctrl+C.

`python3 tools/fake-projector/fakeproj.py zero` starts muted at volume 0, the state where an
unmute command alone can't bring the sound back.

## Connecting to it

- **From the same computer:** connect to `127.0.0.1`, port 4352.
- **Android emulator:** in VMote, tap "Know the IP address?" and enter `10.0.2.2`.
- **iOS Simulator:** enter `127.0.0.1`, or launch VMote with `SIMCTL_CHILD_VMOTE_TEST_IP=127.0.0.1`
  set.

Try it by hand:

```sh
printf '%%1POWR ?\r' | nc 127.0.0.1 4352
```

You'll see the greeting `PJLINK 0`, then `%1POWR=1`. Press Ctrl+C to close the connection.

## What it does and doesn't copy

It does:

- Greet with `PJLINK 0` and end every line with a carriage return, like the real projector.
- Answer the queries VMote uses: power, input, signal, picture mode and the picture mode list,
  fans, temperatures, model, firmware, volume, mute and the picture settings.
- Remember what you set, so a query after a set returns the new value.
- Tie mute to volume the way the Max does: muting drops the volume to 0, and volume 0 reads as
  muted.
- Answer `ERR1` to a query it doesn't know.

It doesn't:

- Ask for a security code.
- Lock settings by video format, or refuse picture modes from another group. Every set
  answers `OK`.
- Limit itself to one connection at a time.
- Go to standby. It keeps answering after `%1POWR 0`.

For how a real projector behaves in those cases, see the
[field notes](../../docs/protocol/field-notes.md).

## Safe by design

The scripts bind to `127.0.0.1` only, so nothing else on your network can find or reach them,
and no real phone will mistake one for your projector.

**Stop it when you're done,** and close any VMote still connected to it. A real projector
allows one connection at a time, and a VMote left connected to the fake one won't reach the
real one.
