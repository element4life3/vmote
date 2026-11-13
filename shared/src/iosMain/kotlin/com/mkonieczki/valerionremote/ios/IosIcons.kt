package com.mkonieczki.valerionremote.ios

// GENERATED from app/src/main/res/drawable by copying each file verbatim: the app and What's new
// icons for the iPhone, decoded at runtime (IosPlatformUi). Re-copy when the Android ones change.

internal const val icLauncherForegroundXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C5A2A08" />
                    <item android:offset="1" android:color="#005A2A08" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#737A3A10"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#737A3A10"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FFEC8A45"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FFEC8A45"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF3A2616" />
                <item android:offset="1" android:color="#FF140A04" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF3A2616" />
                <item android:offset="1" android:color="#FF140A04" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFFFC08A" />
                <item android:offset="1" android:color="#FFE07A30" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icLauncherForegroundCrimsonXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C5A0A10" />
                    <item android:offset="1" android:color="#005A0A10" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#737A1018"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#737A1018"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FFE8505A"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FFE8505A"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF3A1A1D" />
                <item android:offset="1" android:color="#FF140607" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF3A1A1D" />
                <item android:offset="1" android:color="#FF140607" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFFFC6C9" />
                <item android:offset="1" android:color="#FFC8323B" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icLauncherForegroundForestXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C0A4020" />
                    <item android:offset="1" android:color="#000A4020" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#73105A30"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#73105A30"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FF52C083"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FF52C083"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF1C3024" />
                <item android:offset="1" android:color="#FF07110B" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF1C3024" />
                <item android:offset="1" android:color="#FF07110B" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFC8F3D9" />
                <item android:offset="1" android:color="#FF2F9A5E" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icLauncherForegroundMidnightXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C0A2A5A" />
                    <item android:offset="1" android:color="#000A2A5A" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#73103A7A"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#73103A7A"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FF4A9CF0"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FF4A9CF0"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF1E2A3C" />
                <item android:offset="1" android:color="#FF080D16" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF1E2A3C" />
                <item android:offset="1" android:color="#FF080D16" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFC6E4FF" />
                <item android:offset="1" android:color="#FF2F7FD6" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icLauncherForegroundSlateXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C2A2E36" />
                    <item android:offset="1" android:color="#002A2E36" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#733A4048"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#733A4048"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FFBCC1C9"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FFBCC1C9"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF2E3136" />
                <item android:offset="1" android:color="#FF0C0D0F" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF2E3136" />
                <item android:offset="1" android:color="#FF0C0D0F" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFF4F6F9" />
                <item android:offset="1" android:color="#FF8F959E" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icLauncherForegroundVioletXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- The projector as one of the app's rubber keys: a dark body shaded top to bottom with a lit top
     edge, sitting on a soft shadow, with the lens as a lit key in the power-key color in a recessed ring. Kept
     inside the adaptive icon's 66dp safe circle so no launcher mask crops it.
     Also drawn in-app (DiscoveryParts' ProjectorGlyph) on a disc in the power-key color, so it is the single
     source for the projector artwork. The sensor and lens ring are filled with that color here rather
     than left as holes, so the projector looks the same on any backdrop.
     Filled shapes and gradients only, no strokes: on the target phone the platform renderer
     (launcher, splash screen) dropped strokes that Compose drew from the same file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- soft shadow under the projector: a circle squashed into a flat ellipse -->
    <group
        android:pivotX="54"
        android:pivotY="76"
        android:scaleY="0.2">
        <path android:pathData="M24,76a30,30 0,1 0,60 0a30,30 0,1 0,-60 0z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="radial"
                    android:centerX="54"
                    android:centerY="76"
                    android:gradientRadius="30">
                    <item android:offset="0" android:color="#8C2A1050" />
                    <item android:offset="1" android:color="#002A1050" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- the body and stand's hard shadow, just below them -->
    <group android:translateY="1.6">
        <path
            android:fillColor="#733A1870"
            android:fillType="evenOdd"
            android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    </group>
    <group android:translateY="1.2">
        <path
            android:fillColor="#733A1870"
            android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z" />
    </group>
    <!-- power-key color behind the sensor and lens ring (see note at top) -->
    <path
        android:fillColor="#FFA07AF0"
        android:pathData="M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z" />
    <path
        android:fillColor="#FFA07AF0"
        android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z" />
    <!-- body: rubber key shading, with the sensor and lens ring cut out -->
    <path
        android:fillType="evenOdd"
        android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z M36.5,44h5a2.5,2.5 0,0 1,0 5h-5a2.5,2.5 0,0 1,0 -5z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="34"
                android:endX="0"
                android:endY="72">
                <item android:offset="0" android:color="#FF2C2140" />
                <item android:offset="1" android:color="#FF0E0917" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- stand -->
    <path android:pathData="M42,74h24a2,2 0,0 1,2 2a2,2 0,0 1,-2 2h-24a2,2 0,0 1,-2 -2a2,2 0,0 1,2 -2z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="74"
                android:endX="0"
                android:endY="78">
                <item android:offset="0" android:color="#FF2C2140" />
                <item android:offset="1" android:color="#FF0E0917" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lit top edge of the body, clipped to the body's outline -->
    <group>
        <clip-path android:pathData="M32,34h44a4,4 0,0 1,4 4v30a4,4 0,0 1,-4 4h-44a4,4 0,0 1,-4 -4v-30a4,4 0,0 1,4 -4z" />
        <path android:pathData="M28,34h52v6h-52z">
            <aapt:attr name="android:fillColor">
                <gradient
                    android:type="linear"
                    android:startX="0"
                    android:startY="34"
                    android:endX="0"
                    android:endY="39">
                    <item android:offset="0" android:color="#38FFFFFF" />
                    <item android:offset="1" android:color="#00FFFFFF" />
                </gradient>
            </aapt:attr>
        </path>
    </group>
    <!-- recessed ring around the lens: darker toward its outer edge -->
    <path android:pathData="M52.5,49a11.5,11.5 0,1 0,23 0a11.5,11.5 0,1 0,-23 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="64"
                android:centerY="49"
                android:gradientRadius="11.5">
                <item android:offset="0.6" android:color="#00000000" />
                <item android:offset="1" android:color="#59000000" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens: a lit key in the power-key color -->
    <path android:pathData="M57,49a7,7 0,1 0,14 0a7,7 0,1 0,-14 0z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="62"
                android:centerY="46"
                android:gradientRadius="9">
                <item android:offset="0" android:color="#FFE8DCFF" />
                <item android:offset="1" android:color="#FF7E4FD6" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- lens glint -->
    <path
        android:fillColor="#8CFFFFFF"
        android:pathData="M58.6,45.6a2.6,1.5 0,1 0,5.2 0a2.6,1.5 0,1 0,-5.2 0z" />
</vector>
"""

internal const val icVolumeKeysXml = """<?xml version="1.0" encoding="utf-8"?>
<!-- Status bar icon for the Device volume buttons notification (VolumeKeysService): a speaker. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z" />
</vector>
"""
