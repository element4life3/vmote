# iPhone app icon

`iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png` (1024×1024, no transparency) is the
Android launcher icon (Cinema theme), drawn from the same vector files and cropped to the adaptive
icon's visible 72dp, like the Play Store icon. To redo it after changing the Android icon:

```
python3 docs/ios/vd2svg.py app/src/main/res/drawable/ic_launcher_background.xml \
    app/src/main/res/drawable/ic_launcher_foreground.xml "18 18 72 72" /tmp/icon.svg
printf '<!doctype html><html><head><style>html,body{margin:0;width:1024px;height:1024px;overflow:hidden}</style></head><body>%s</body></html>' "$(cat /tmp/icon.svg)" > /tmp/icon.html
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
    --force-device-scale-factor=1 --window-size=1024,1024 --screenshot=iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png file:///tmp/icon.html
```

iOS keeps one icon (no per-theme launcher icons like Android's): changing a home screen icon
pops a system alert on iOS, which VMote's theme picker shouldn't cause.
