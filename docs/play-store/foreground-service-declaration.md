# Foreground service declaration (1.12)

Play Console → Policy and programs → App content → Foreground service permissions.
Needed since 1.12 (versionCode 14) added `FOREGROUND_SERVICE_CONNECTED_DEVICE` for VolumeKeysService.

## What Play actually asked (2026-10-25)

Reached from the release's preview error "You must let us know whether your app uses any Foreground Service
permissions" → Go to declaration. The form only asked which task uses FOREGROUND_SERVICE_CONNECTED_DEVICE
(ticked **Continuous data transfer to an external device**) and a video link (Drive, anyone with the link):
https://drive.google.com/file/d/1gFwBHmK3ClfR4TE5QStKWvNEHoSvXXp8/view?usp=sharing

The texts below weren't asked for; keep them in case review asks for a description.

## Type

Connected device

## Describe the feature

```
VMote is a remote control app for Valerion projectors on the same Wi-Fi network. With the optional "Also in the background" setting (Settings → Phone volume buttons, off by default), the phone's volume buttons change the projector's volume while the user is in other apps or the phone is locked. The service keeps a network connection to the user's projector and sends a volume command each time the user presses a volume button. It shows a notification with a Stop button the whole time it runs. It stops on its own as soon as the projector goes into standby or stops answering, when the user taps Stop, or when the user turns the setting off.
```

## User impact if the task is deferred or interrupted

```
The task is the user pressing their phone's volume buttons to change the projector's volume, so it must happen right away. If it were deferred, the volume would change late or not at all, which is confusing during a movie. If the service were stopped, the volume buttons would change the phone's own volume instead of the projector's, and the user would have to unlock the phone and reopen the app to adjust the projector's volume.
```

## Video

`VMote-1.12-volume-buttons-demo.mp4` (42 s, recorded on an emulator connected to a test projector):
turning the setting on and allowing notifications, the notification, volume button presses from the Home
screen changing the projector's volume (shown in the notification and the system volume panel), and Stop.
Upload it as an unlisted YouTube video or a Google Drive link anyone can view, and paste the link into the form.
