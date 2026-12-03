# VMote help: fixing common problems

Most problems come down to one of a few causes. Find what you're seeing below.

- [VMote can't find or connect to my projector](#vmote-cant-find-or-connect-to-my-projector)
- ["Another device is connected"](#another-device-is-connected)
- [VMote won't turn my projector on](#vmote-wont-turn-my-projector-on)
- [It worked yesterday and can't connect today](#it-worked-yesterday-and-cant-connect-today)
- [The security code isn't accepted](#the-security-code-isnt-accepted)
- [A picture setting says Locked](#a-picture-setting-says-locked)
- [A picture mode isn't available](#a-picture-mode-isnt-available)
- [Color temperature shows the wrong value](#color-temperature-shows-the-wrong-value)
- [Volume doesn't behave as expected](#volume-doesnt-behave-as-expected)
- [A setting I want isn't in VMote](#a-setting-i-want-isnt-in-vmote)
- [Still stuck?](#still-stuck)

## VMote can't find or connect to my projector

Check these in order.

1. **The projector is on.** In standby it leaves the network, so VMote can't find it. Turn it
   on with its own remote the first time.
2. **AWOL Link is on.** On the projector: All Settings → Inputs → External Inputs → AWOL Link.
   This is the most common cause. It can turn off after a reset or a firmware update.
3. **Your device and the projector are on the same network.** A guest network, a second router
   or mobile data will not work. Turn off any VPN on your phone or tablet.
4. **On iPhone and iPad, VMote has Local Network access.** Open the Settings app → Privacy &
   Security → Local Network, and turn VMote on. Without it, iOS blocks VMote from the projector.
5. **The firmware is new enough.** AWOL Link needs `V0000.01.00E.Q0718` or newer. Check under
   All Settings → Help & Feedback → System Message → Software Version.

If the search still finds nothing, tap "Know the IP address?" and type it in. The projector
shows its address under All Settings → System → About → Status.

## "Another device is connected"

The projector lets one app or device use AWOL Link at a time. Something else is holding that
connection:

- VMote open on another phone or tablet. Close it there.
- A Home Assistant integration, a home control system or a browser remote. Pause or
  disconnect it while you use VMote.

VMote connects as soon as the other one lets go.

## VMote won't turn my projector on

A projector in standby is off the network, so VMote wakes it with a special network message.
That needs three things.

1. **The projector's MAC address is saved in VMote.** Find it on the projector under All
   Settings → System → About → Status. Type it in, or scan it with the camera, in VMote's
   Settings.
2. **It's the Wi-Fi MAC address.** The VisionMaster Max can only be woken over Wi-Fi, not over
   an Ethernet cable.
3. **The projector is in standby, not fully off.** If it has been unplugged, or an auto
   power-off timer turned it fully off, only its own remote can turn it on.

After many hours in standby, some projectors stop responding to the wake message. If that
happens, use the projector's remote once; VMote works again as soon as it's on.

## It worked yesterday and can't connect today

Your router may have given the projector a new address. VMote searches for it by itself when
that happens, which takes a few seconds. If it doesn't reconnect:

- Make sure the projector is on and AWOL Link is still on.
- In VMote's Settings, compare the projector's IP address with the one the projector shows
  under All Settings → System → About → Status.

To stop the address changing, reserve one for the projector in your router's settings (often
called "DHCP reservation" or "static IP").

## The security code isn't accepted

- The code is the one set on the projector's AWOL Link screen. It isn't your Wi-Fi password.
- If you just changed the code, turn AWOL Link off, enter the code, and turn AWOL Link back on.
  Some projectors only start using a new code after that.
- You can remove the code on the same screen if you don't need one.

## A picture setting says Locked

The projector itself locks some settings depending on what's playing. VMote shows the lock so
you don't tap a key that would do nothing.

- **Gamma** can only be changed while standard (SDR) video plays.
- **Tone mapping** can only be changed while HDR10 video plays.
- **Aspect ratio** needs a source playing on an HDMI input.

Laser brightness, black level, motion and color temperature can be changed in every format.

## A picture mode isn't available

- The projector only accepts modes for the kind of video playing right now. Dolby Vision modes
  work during Dolby Vision, HDR modes during HDR, and so on.
- Game modes only work with a source on an HDMI input, not in the built-in apps.

## Color temperature shows the wrong value

This is a bug in the projector, confirmed by AWOL: color temperature misbehaves when the
projector's menu language is anything other than English (US). Warm 1 and Warm 2 can't be set,
and the wrong value shows.

Until AWOL fixes it in a firmware update, set the projector's language to English (US) under
All Settings → System → Language.

## Volume doesn't behave as expected

- **With a receiver or soundbar:** volume up, down and mute work. Volume presets (the LEVEL
  key) can't set a level, because the projector doesn't pass exact levels to outside audio
  gear.
- **Holding a volume key feels slow:** that's deliberate. The projector overshoots when presses
  arrive quickly, so VMote paces them.
- **Unmute did nothing:** update VMote. Version 1.15 fixed unmuting when the volume was at zero.

## A setting I want isn't in VMote

VMote can only change what AWOL Link offers. If a setting isn't in VMote, the projector doesn't
give apps access to it yet. AWOL adds commands in firmware updates, and VMote adds them when
they appear.

## Still stuck?

In VMote, open Settings → Send feedback. That starts an email with your projector's details
filled in, which makes the problem much quicker to find. Or email
[vmote.remote@gmail.com](mailto:vmote.remote@gmail.com) and include:

- Your projector model and your phone or tablet model
- What you tapped and what happened
- The exact message VMote showed

---

VMote is an independent app. It is not made, endorsed or supported by Valerion or AWOL Vision.
