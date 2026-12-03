# Which projectors VMote works with

VMote works with Valerion projectors that have **AWOL Link**: the VisionMaster Plus, Plus2, Pro,
Pro2 and Max. AWOL Link needs firmware `V0000.01.00E.Q0718` or newer (check under All Settings →
Help & Feedback → System Message → Software Version).

The table shows what is known for each model and where it comes from. VMote is developed and
tested on a VisionMaster Max. Everything else comes from owners.

| | Max | Pro2 | Plus2 | Plus | Pro |
|---|---|---|---|---|---|
| **Source** | Tested by the developer | Owner reports | Owner report | Owner report | No reports yet |
| **Remote keys, inputs, volume** | Works | Works | Works | Works | Expected to work |
| **Picture modes and settings** | Works | Works | Works | Works | Expected to work |
| **Status readout** | Works | Works | Not reported | Not reported | Expected to work |
| **Zoom and focus** | Works | Not reported | Works | Not reported | Expected to work |
| **Lens shift** | Works | Not on this model | Not on this model | Not on this model | Not on this model |
| **Wake from standby** | Works, over Wi-Fi only | Works; see below | Works with the MAC address | Not reported | Not reported |
| **Motion: Film** | Works | Refused by the projector | Not reported | Not reported | Not reported |
| **Picture mode names** | Vivid, Theater (some units say Cinema) | Not reported | Not reported | Dynamic, Cinema | Not reported |

"Expected to work" means the model uses the same AWOL Link commands, but no owner has confirmed
it yet.

## Notes by model

**VisionMaster Max**

- In standby it leaves the network within about 20 seconds, so powering on needs its MAC
  address. Waking works over Wi-Fi only; AWOL confirms the Max has no Wake-on-LAN over Ethernet.
- After many hours in standby, waking sometimes fails and the physical remote is needed.

**VisionMaster Pro2**

- Owners disagree on standby. One reports the projector stays reachable in standby and powers
  on without a MAC address. Another, on the same firmware, reports it leaves the network like
  the Max. Saving the MAC address in VMote covers both.
- The Home screen shows as "No signal" in VMote's status. That is how the Pro2 reports it.

**VisionMaster Plus2**

- Leaves the network about 30 seconds after power-off, so powering on needs the MAC address.

**VisionMaster Plus**

- Uses Dynamic and Cinema where the Max uses Vivid and Theater. VMote reads the names from the
  projector, so the Picture tab shows your projector's own names.

## Things that apply to every model

- VMote can only change what AWOL Link offers. Settings missing from VMote are missing from
  AWOL Link.
- Color temperature misbehaves when the projector's menu language isn't English (US). That is a
  projector bug AWOL has confirmed.
- With a receiver or soundbar, volume presets can't set a level. Volume up, down and mute still
  work.

The technical detail behind all of this is in the [field notes](field-notes.md).

## Tell me about yours

If you own a Plus, Plus2, Pro or Pro2, a short report helps fill this table in:
[report how VMote works on your model](https://github.com/element4life3/vmote/issues/new/choose),
or email [vmote.remote@gmail.com](mailto:vmote.remote@gmail.com).
