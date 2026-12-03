# AWOL Link field notes

What Valerion projectors really do over AWOL Link, measured while building VMote. AWOL's own
tables ([here](README.md)) list the commands. These notes cover what the tables leave out, and
the places where a real projector behaves differently.

**How to read this.** Unless a note says otherwise, it was measured on a VisionMaster Max running
firmware `V0000.01.00E.Q0718`, the oldest firmware with AWOL Link. Notes from other owners name
their source. A different model or firmware may behave differently, so treat every note as "seen
on this projector", and test on yours before relying on it.

If you find something that differs, or something new, please
[open a model report](https://github.com/element4life3/vmote/issues/new/choose).

## Contents

- [The basics](#the-basics)
- [Finding the projector](#finding-the-projector)
- [The security code](#the-security-code)
- [One connection at a time](#one-connection-at-a-time)
- [Off, standby and AWOL Link off](#off-standby-and-awol-link-off)
- [Waking from standby](#waking-from-standby)
- [Power commands](#power-commands)
- [Picture modes](#picture-modes)
- [Settings that lock by video format](#settings-that-lock-by-video-format)
- [Aspect ratio](#aspect-ratio)
- [Volume and mute](#volume-and-mute)
- [Lens menus](#lens-menus)
- [Reading the signal (`%3SINF`)](#reading-the-signal-3sinf)
- [Menu language bug](#menu-language-bug)
- [Things the projector can't tell you](#things-the-projector-cant-tell-you)
- [Status Notification](#status-notification)
- [A safe way to test](#a-safe-way-to-test)
- [Thanks](#thanks)

## The basics

- **Transport:** a TCP session on port 4352. Text is plain ASCII.
- **Line endings:** every command and reply ends in a carriage return (`\r`), not a newline.
- **Greeting:** on connect the projector sends `PJLINK 0` when no security code is set, or
  `PJLINK 1 <8 hex characters>` when one is.
- **Commands:** `%<class><4 letters> <parameter>`, for example `%1POWR 1`. A query uses `?` as
  the parameter: `%1POWR ?`.
- **Replies:** `%1POWR=OK` for a set, `%1POWR=1` for a query.
- **Speed:** most replies arrive in 70 to 190 ms. A picture mode change can take more than
  2.5 seconds, so match each reply to its command by name and don't rely on fixed waits.

Error replies:

| Reply | Meaning | When you see it |
|---|---|---|
| `ERR1` | Unknown command | The projector has no such command |
| `ERR2` | Bad parameter | The value is out of range, or isn't offered right now |
| `ERR3` | Unavailable now | The setting exists but is locked in the current state |
| `ERR4` | Projector failure | Seen on picture mode changes that worked (see below) |
| `PJLINK ERRA` | Wrong security code | Sent during sign-in, then the projector closes the connection |

`ERR3` versus `ERR1` is a handy probe. A made-up command returns `ERR1`, while a real command
that can't be used right now returns `ERR3`. For example, `%3SNDM ?`, `%3AUDI ?`, `%3BASS ?` and
`%3TREB ?` all returned `ERR3` on the Home screen, so they exist.

On a VisionMaster Pro2, an unknown class 3 query echoes the question mark in the reply header:
`%3ZZZZ?=ERR1` (reported in [ha-valerion](https://github.com/The-HBA/ha-valerion)).

## Finding the projector

- Broadcast `%2SRCH` over UDP to port 4352. The projector answers `%2ACKN=<device name>`.
- The reply holds only the name, for example `VisionMaster Max x Valerion Visionmaster`. It
  has no MAC address and no model code.
- The search works whether or not a security code is set.
- With AWOL Link turned off, or in standby, the projector doesn't answer the search.
- `%1INF1 ?` returns the maker (`AWOL VISION`) and `%1INF2 ?` the model (`VisionMaster Max`).
  The class 2 forms return the same values. `%1INFO ?` returns the color, such as
  `Obsidian Black`, and `%2SVER ?` the firmware version.
- The projector's address is assigned by the router and changes often, sometimes after a single
  night in standby. Search again when the saved address stops answering. The old address may by
  then belong to a different device.

## The security code

The code is set on the projector's AWOL Link screen (up to 32 characters). Valerion's sign-in is
**not** the standard PJLink one.

1. The projector greets with `PJLINK 1 <random>`, where the random part is 8 hex characters.
2. The client sends one line holding only `md5(code + random)`: lowercase hex, with the **code
   first**, ending in `\r`.
3. The projector answers `PJLINK 1 OK`, or `PJLINK ERRA` and closes.
4. Commands then follow as normal, with no digest in front.

Standard PJLink does it the other way around: `md5(random + code)`, placed in front of the first
command. The Valerion projector rejects that.

One more thing, reported on a Pro2 in [ha-valerion](https://github.com/The-HBA/ha-valerion): a
new code only takes effect after you turn AWOL Link off, enter the code, and turn it back on.

## One connection at a time

The projector serves one AWOL Link session at a time.

- A second connection is accepted at the TCP level but gets **no greeting** while the first is
  open.
- The moment the first one closes, the waiting connection is greeted.
- So "connected but no `PJLINK` line within a few seconds" means another app or device holds
  the session. VMote waits 3 seconds, then tells the owner another device is connected.

Anything that stays connected locks out everything else: a phone app, a Home Assistant
integration, a control system or a browser remote. If you need several clients, connect, send
and disconnect, or put a small proxy in front that shares one session.

## Off, standby and AWOL Link off

These three states look different on the network, which is how VMote chooses its message.

| State | TCP port 4352 | Ping | Search reply |
|---|---|---|---|
| On, AWOL Link on | Opens, greets | Yes | Yes |
| On, AWOL Link off | **Refused** | Yes | No |
| Standby, first seconds | Opens, may not greet | Yes | No |
| Standby, after about 20 seconds | No answer (times out) | No | No |

- A refused connection means something is awake at that address but nothing listens on the
  port. That fits AWOL Link being off. It doesn't prove it, because a different device that took
  over the projector's old address refuses the same way.
- A timeout fits standby, a wrong network, or a projector that is unplugged.
- A Pro2 behaves the same with AWOL Link off: refused, while ping still answers (reported in
  ha-valerion).

**Standby differs between projectors.**

- The Max leaves the network completely within about 20 seconds of `%1POWR 0`.
- One Pro2 owner reports a "light standby": the projector reports `POWR=0` but keeps answering
  every query for more than 70 minutes, and `%1POWR 1` turns it on without Wake-on-LAN.
- A second Pro2 owner on the same firmware reports the opposite: it leaves the network.
- A Plus2 owner reports it leaves the network after about 30 seconds.

So don't assume by model. Try the power command, and fall back to Wake-on-LAN.

## Waking from standby

- A Wake-on-LAN magic packet wakes the Max: six `FF` bytes, then the MAC address 16 times, sent
  as a UDP broadcast to port 9. It comes fully on in 2 to 3 seconds.
- **The Max wakes over Wi-Fi only.** AWOL support confirmed that Wake-on-LAN over Ethernet is
  not available on the Max. Use the Wi-Fi MAC address.
- **The MAC address can't be read over AWOL Link.** No command returns it, the search reply
  doesn't include it, and the projector sends nothing when it wakes. Phones hide the network's
  address table from apps. The owner has to supply it, from All Settings → System → About →
  Status. VMote reads it off that screen with the phone's camera.
- With the projector's "Network IP Control Port" setting enabled, the packet only brings the
  network up for a moment. The projector goes back to sleep unless `%1POWR 1` follows within a
  few seconds. VMote sends the packet, then keeps retrying the power command until the
  projector answers, which covers both cases.
- While the projector is starting, `%1POWR 1` can return `ERR2`. That is normal.
- After a wake the projector often has a new address, so search between retries.
- After many hours in standby, waking has sometimes failed on the Max and the physical remote
  was needed. The cause was not found. AWOL support suggests checking the auto power-off timer,
  which turns the projector fully off; this projector had none set.

## Power commands

- `%1POWR 1` on, `%1POWR 0` standby, `%1POWR ?` returns `1` or `0`.
- Reported on a Pro2 in ha-valerion: `%1POWR 0` is refused with `ERR2` shortly after power-on,
  and works when retried (that integration retries every 2 seconds for up to 30 seconds).
  `%1POWR 2` is always refused with `ERR2`.
- Measured on the Max (three wakes by Wake-on-LAN): the refusal only happens in the first
  couple of seconds, while `%1POWR ?` still answers `0`. In one wake, the projector answered at
  1.6 seconds with `0`, refused `%1POWR 0` with `ERR2`, and then that connection went silent.
  A new connection about 10 seconds later read `1` and accepted standby straight away. In
  another wake it already read `1` at 1.7 seconds and accepted standby the first time. So on the
  Max, once `%1POWR ?` reads `1`, standby works without a retry. It left the network about
  15 seconds after standby.

## Picture modes

- **Ask the projector for its modes.** `%3PICL ?` returns the modes that can be chosen right
  now, in the projector's own names, comma separated. AWOL's table doesn't make this clear, and
  it's the most reliable source.
- The list covers only the group for what's playing:

  | Playing | `%3PICL ?` on the Max |
  |---|---|
  | SDR, built-in app or Home screen | `Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE` |
  | SDR, HDMI | The same, plus `PC/Game` |
  | HDR10, HDMI | `HDR Vivid`, `HDR Standard`, `HDR Sports`, `HDR Energy Saving`, `HDR Game`, `HDR Theater`, `FILMMAKER MODE`, `IMAX Mode` |
  | HDR10, built-in app | The HDMI list without `HDR Game` |
  | HDR10+ | `HDR10+ Vivid,HDR10+ Standard,HDR10+ Theater` |
  | Dolby Vision | `Dolby Vision Bright,Dolby Vision Dark,Dolby Vision Custom` |

- **Modes from another group are refused.** During Dolby Vision, `%3PICT Theater` and
  `%3PICT HDR Theater` return `ERR2`.
- **Game modes need an HDMI source.** Built-in apps refuse `PC/Game`, `HDR Game` and
  `Dolby Vision Game` with `ERR2`.
- **`FILMMAKER MODE` has the same name in SDR and HDR.** AWOL support says it belongs to the SDR
  profile, so you can't tell the two apart by name. Use the signal's HDR field.
- **Names differ by projector.** Some units say `Cinema` where others say `Theater`, and
  `Dynamic` where others say `Vivid`. One owner's Plus lists Dynamic, Cinema and HDR Cinema. An
  owner's Max in Italy shows SDR `Cinema` but `HDR Theater`. AWOL support calls it a regional
  naming difference with the same picture. Learn the names from `%3PICL`, not from a model
  table.
- **Names over AWOL Link stay in English** whatever the menu language. In Italian the menu shows
  "Teatro" and the reply still says `Theater`.
- **`ERR4` on a successful change.** On the Home screen, `%3PICT <mode>` changes the mode and
  still answers `ERR4`. Re-sending the mode that is already active can also answer `ERR4`. AWOL
  support confirmed it as a firmware bug with a fix planned. Read `%3PICT ?` afterwards to see
  what happened.
- **Settings are stored per picture mode.** Laser level, color temperature, black level, motion
  and gamma each belong to the current mode. Change them in Sports, switch to Standard and back,
  and Sports still has your changes. So when applying several settings, set the picture mode
  first.

## Settings that lock by video format

Measured in all five formats on the Max, by re-sending each setting's current value:

| Setting | SDR | HDR10 | HDR10+ | HLG | Dolby Vision |
|---|---|---|---|---|---|
| Gamma (`%3GAMA`) | Changeable | Locked | Locked | Locked | Locked |
| Dynamic tone mapping (`%3DYTM`) | Locked | Changeable | Locked | Locked | Locked |
| Laser level (`%3LASL`) | Changeable | Changeable | Changeable | Changeable | Changeable |
| Enhanced black level (`%3ENBL`) | Changeable | Changeable | Changeable | Changeable | Changeable |
| Motion (`%3MOTN`) | Changeable | Changeable | Changeable | Changeable | Changeable |
| Color temperature (`%3CLTP`) | Changeable | Changeable | Changeable | Changeable | Changeable |

- A locked setting answers `ERR3` to a set.
- **A locked setting can still read as a normal value.** In Dolby Vision, gamma reads `1` (2.2)
  and tone mapping reads `0`, yet both refuse a change. You can't tell a lock from the reading.
- In HDR, gamma reads values AWOL's table doesn't list: `4` in HDR10 and HDR10+ (the ST 2084
  curve) and `5` in HLG.
- A 3D Blu-ray (frame packing) also locks motion, tone mapping and aspect ratio. The signal
  reads `1920*2205p@24Hz`. A Pro2 matched this exactly.
- Model differences reported in ha-valerion: a Pro2 refuses `%3MOTN 2` (Film) with `ERR2`, and
  refuses gamma in HDR10 FILMMAKER MODE. Film works on the Max.
- `%3MOTN` values 3, 4 and 5 mean Clear, Standard and Smooth. AWOL's Command Set tab says
  Standard, Smooth, Smooth; the Response Data tab is the correct one, checked against the
  projector's menu.
- `%3CLTP`: 0 Warm 1, 1 Warm 2, 2 Standard, 3 Cool. `%3CLTP 4` answers `ERR2`.

## Aspect ratio

AWOL's table lists `%3ASPR ?` as read-only. **Setting it works.**

| Value | Aspect ratio | Value | Aspect ratio |
|---|---|---|---|
| 0 | Auto | 5 | 32:9 |
| 1 | 4:3 | 6 | Anamorphic 16:9 |
| 2 | Zoom | 7 | Anamorphic 2.39:1 |
| 3 | 16:9 | 8 | Anamorphic 1.85:1 |
| 4 | 21:9 | 9 | Anamorphic 2.0:1 |

- With an HDMI source playing, every value from 0 to 9 answered `OK`, read back as set, and
  visibly changed the picture.
- On the Home screen input with no signal, it's locked: a new value answers `ERR2` and the
  current value answers `ERR3`.

## Volume and mute

- **Mute:** `%1AVMT ?` returns `20` (unmuted) or `21` (muted). `%1AVMT 21` and `%1AVMT 20` set
  it, and the query follows at once. It also follows mutes made with the physical remote.
- **Volume steps:** `%2SVOL 1` (up) and `%2SVOL 0` (down) answer in under 100 ms, but the
  projector doesn't apply presses one for one. It treats fast presses like a held key:

  | Gap between presses | What happened |
  |---|---|
  | 150 ms | 10 presses moved 9 to 10 steps, and the volume kept drifting for seconds |
  | 250 ms | 8 presses moved 12 to 14 steps, still moving 1.2 s after the last press |
  | 400 ms | No overshoot after release, though some presses were ignored |

  For hold-to-repeat, about 400 ms between presses is the safe pace.
- **Absolute volume:** `%3VOLM <n>` works with the projector's built-in speakers. The level
  jumps to `n` and `%3VOLM ?` reads it back.
- **With a receiver or soundbar it doesn't.** `%3VOLM <n>` answers `OK`, but the receiver just
  steps down 0.5 dB whatever `n` is, and `%3VOLM ?` keeps its old reading. AWOL support confirms
  `%3VOLM` never controls external audio gear. You can detect this case: set a level, read it
  back, and if the reading didn't follow, sound is going to external gear.
- **Mute is tied to volume.** Muting sets the volume to 0, and unmuting restores it. Setting the
  volume to 0 reads as muted. At volume 0, `%1AVMT 20` answers `OK` but the projector stays
  muted, because there is no level to return to. One `%2SVOL 1` unmutes it.
- **Take care with levels.** On the built-in speakers, 25 is already very loud, and 95 to 100
  can rattle them. Test with low numbers.

## Lens menus

AWOL Link can only **open** the projector's Lens shift, Zoom and Focus menus. The adjusting is
done with the arrow keys.

- One Back closes a lens menu.
- Opening a second lens menu stacks it on the first, and each then needs its own Back. Close
  the open one before switching.
- The menus stay up until closed.
- In Zoom, the Menu key swaps between size (left and right) and position (all four arrows). In
  Lens shift, Menu resets the position. Focus uses up and down.
- The remote's "hold OK to reset zoom" can't be sent. AWOL Link has single presses only.
- Don't send a Back you don't need. With no lens menu open, it goes back in whatever app is
  playing.
- Only the Max has lens shift. A Pro2 answers `%3LSMN ?` with `ERR3`, and a Plus2 refuses the
  lens shift menu (both reported in ha-valerion).

## Reading the signal (`%3SINF`)

`%3SINF ?` returns six fields: `<video> <audio> <depth> <color format> <HDR> <primaries>`, for
example `3840*2160p@24Hz 4 2 0 4 2`. AWOL's official code table is in
[`awol-link-sinf-codes.csv`](awol-link-sinf-codes.csv).

| Field | Codes |
|---|---|
| Audio | 0 PCM, 1 AAC, 2 HE-AAC, 3 Dolby Audio, 4 Dolby Atmos, 5 DTS, 6 DTS-HD, 7 DTS:X, 8 MP3, 9 FLAC, 10 WMA, 11 MPEG, 12 Other, 13 Multi |
| Depth | 0 6-bit, 1 8-bit, 2 10-bit, 3 12-bit, 4 16-bit |
| Color format | 0 4:2:0, 1 4:2:2, 2 4:4:4, 3 RGB |
| HDR | 0 SDR, 1 HDR10, 2 HLG, 3 HDR10+, 4 Dolby Vision |
| Primaries | 0 BT.709, 1 DCI-P3, 2 BT.2020 |

255 means "not available" in any field.

- **No signal** looks different by model: any rate of `@0Hz` means no picture. A Pro2 reports
  `00p@0Hz 0 255 3 0 0`.
- **Audio 13 "Multi"** means the stream carries several audio tracks, such as different
  languages. It doesn't mean multichannel (per AWOL support).
- **Audio 3 during an Atmos movie** is likely Dolby TrueHD Atmos, which the projector can't
  decode, so it reports plain Dolby Audio (per AWOL support).
- The Home screen reports SDR.
- Readings lag what's on screen by about half a second. AWOL support calls that normal.

## Menu language bug

With the projector's menu language set to anything other than English (US), color temperature
breaks over AWOL Link. Reproduced with English (UK):

- The menu shows Warm 1, but `%3CLTP ?` returns `2` (Standard).
- `%3CLTP 0` and `%3CLTP 1` answer `ERR2`. `%3CLTP 3` still works.
- Switching the language back to English (US) fixes it at once.

AWOL support confirmed the bug, said it may affect other commands, and plans a fix in a future
firmware. Other settings read correctly in the languages tried. The language is under All
Settings → System → Language.

## Things the projector can't tell you

- **Laser hours.** `%1LAMP ?`, `%2LAMP ?` and `%1ERST ?` all answer `ERR1`.
- **Its MAC address** (see [Waking from standby](#waking-from-standby)).
- **Which audio output is in use.** You can only infer it from the volume read-back.
- **Whether a setting is locked,** until you try to set it.

## Status Notification

The AWOL Link screen has a "Status Notification" field that takes one IPv4 address. As
documented in [ha-valerion](https://github.com/The-HBA/ha-valerion), the projector then sends
UDP messages to port 4352 at that address, with no sign-in:

- `%2LKUP=<name>` when AWOL Link comes up
- `%2INPT=<n>` when the input changes
- `%2POWR=0` or `%2POWR=1` on power changes

Nothing is sent for volume. The field can't be saved empty; enter `127.0.0.1` to stop the
messages. It suits an always-on server more than a phone app.

## A safe way to test

To learn whether a setting is locked without changing anything, **re-send its current value**.
Read the setting, send that same value back, and look at the reply: `OK` means it can be
changed, `ERR3` means it's locked. Nothing on screen changes. Picture mode is the exception,
since re-sending the active mode can answer `ERR4`.

To try all this without a projector, use the stand-ins in
[`tools/fake-projector/`](../../tools/fake-projector/).

## Thanks

- **Hattan**, whose Home Assistant integration [ha-valerion](https://github.com/The-HBA/ha-valerion)
  documents the Pro2 and collects reports from other owners.
- **seve20p** on Reddit, who built a browser remote for these projectors and shared the
  anamorphic aspect ratio values and how absolute volume behaves on the built-in speakers.
- **AWOL Vision's support team**, for the official `%3SINF` table and for answering questions
  about waking, audio codes and picture mode names.
- [tinogo/uc-intg-awol-valerion](https://github.com/tinogo/uc-intg-awol-valerion), whose code
  showed the security code sign-in that the projector accepts.
- The VMote beta testers who reported what their own projectors showed.
