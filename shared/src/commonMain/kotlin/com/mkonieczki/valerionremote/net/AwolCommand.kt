package com.mkonieczki.valerionremote.net

/** A command to send to the projector over AWOL Link, and a human-readable label for it. */
data class AwolCommand(val code: String, val label: String)

object AwolCommands {
    const val PORT = 4352

    val SEARCH = AwolCommand("%2SRCH", "Search")

    // Power
    val POWER_ON = AwolCommand("%1POWR 1", "Power On")
    val POWER_STANDBY = AwolCommand("%1POWR 0", "Standby")
    val POWER_OFF = AwolCommand("%1POWR 2", "Power Off")
    val POWER_QUERY = AwolCommand("%1POWR ?", "Power Status")

    // Identity: the model, e.g. "VisionMaster Max" (the sheet lists Plus, Plus2, Pro, Pro2, Max).
    val PRODUCT_NAME_QUERY = AwolCommand("%1INF2 ?", "Product Name")

    // The projector's firmware, e.g. "V0000.01.00E.Q0718 23 OEM01.0.0.0" (verified on a Max).
    val FIRMWARE_QUERY = AwolCommand("%2SVER ?", "Firmware")

    // Input
    val INPUT_HOME = AwolCommand("%1INPT 30", "Home")
    val INPUT_HDMI1 = AwolCommand("%1INPT 31", "HDMI 1")
    val INPUT_HDMI2 = AwolCommand("%1INPT 32", "HDMI 2")
    val INPUT_HDMI3 = AwolCommand("%1INPT 33", "HDMI 3")
    val INPUT_QUERY = AwolCommand("%1INPT ?", "Input Status")

    // Mute
    val MUTE_ON = AwolCommand("%1AVMT 21", "Mute")
    val MUTE_OFF = AwolCommand("%1AVMT 20", "Unmute")
    val MUTE_QUERY = AwolCommand("%1AVMT ?", "Mute Status")

    // Simple relative volume (class 2)
    val VOLUME_DOWN = AwolCommand("%2SVOL 0", "Volume Down")
    val VOLUME_UP = AwolCommand("%2SVOL 1", "Volume Up")

    // Absolute volume (class 3)
    val VOLUME_QUERY = AwolCommand("%3VOLM ?", "Volume Status")
    fun volumeSet(level: Int): AwolCommand {
        require(level in 0..100) { "Volume must be 0..100" }
        return AwolCommand("%3VOLM $level", "Volume $level")
    }

    // D-pad / remote navigation (class 3)
    val NAV_UP = AwolCommand("%3RCNC 0", "Up")
    val NAV_DOWN = AwolCommand("%3RCNC 1", "Down")
    val NAV_LEFT = AwolCommand("%3RCNC 2", "Left")
    val NAV_RIGHT = AwolCommand("%3RCNC 3", "Right")
    val NAV_OK = AwolCommand("%3RCNC 4", "OK")
    val NAV_RETURN = AwolCommand("%3RCNC 5", "Return")
    val NAV_MENU = AwolCommand("%3RCNC 6", "Menu")
    val NAV_SETTINGS = AwolCommand("%3RCNC 7", "Settings")
    val NAV_HOME = AwolCommand("%3RCNC 8", "Home")

    // Picture modes, grouped the way the AWOL Link command sheet groups them
    val PICTURE_MODES_SDR = listOf(
        AwolCommand("%3PICT Standard", "Standard"),
        AwolCommand("%3PICT Vivid", "Vivid"),
        AwolCommand("%3PICT Sports", "Sports"),
        AwolCommand("%3PICT Energy Saving", "Energy Saving"),
        AwolCommand("%3PICT PC/Game", "PC/Game"),
        AwolCommand("%3PICT Theater", "Theater"),
        AwolCommand("%3PICT FILMMAKER MODE", "Filmmaker"),
    )
    val PICTURE_MODES_HDR = listOf(
        AwolCommand("%3PICT HDR Standard", "Standard"),
        AwolCommand("%3PICT HDR Vivid", "Vivid"),
        AwolCommand("%3PICT HDR Sports", "Sports"),
        AwolCommand("%3PICT HDR Energy Saving", "Energy Saving"),
        AwolCommand("%3PICT HDR Game", "Game"),
        AwolCommand("%3PICT HDR Theater", "Theater"),
        AwolCommand("%3PICT IMAX Mode", "IMAX Mode"),
    )
    val PICTURE_MODES_HDR10_PLUS = listOf(
        AwolCommand("%3PICT HDR10+ Standard", "Standard"),
        AwolCommand("%3PICT HDR10+ Vivid", "Vivid"),
        AwolCommand("%3PICT HDR10+ Game", "Game"),
        AwolCommand("%3PICT HDR10+ Theater", "Theater"),
    )
    val PICTURE_MODES_DOLBY_VISION = listOf(
        AwolCommand("%3PICT Dolby Vision Bright", "Bright"),
        AwolCommand("%3PICT Dolby Vision Dark", "Dark"),
        AwolCommand("%3PICT Dolby Vision Custom", "Custom"),
        AwolCommand("%3PICT Dolby Vision Game", "Game"),
    )
    val PICTURE_MODE_QUERY = AwolCommand("%3PICT ?", "Picture Mode Status")
    // The modes the projector will take right now, in its own names and menu order, for the playing
    // format only (see PictureModeList.kt). In AWOL's sheet as "Picture modes:"; measured 2026-10-09.
    val PICTURE_MODE_LIST_QUERY = AwolCommand("%3PICL ?", "Picture Mode List")

    // Laser luminance, 0..10
    val LASER_LUMINANCE_QUERY = AwolCommand("%3LASL ?", "Laser Luminance Status")
    fun laserLuminance(level: Int): AwolCommand {
        require(level in 0..10) { "Laser luminance must be 0..10" }
        return AwolCommand("%3LASL $level", "Laser Luminance $level")
    }

    // Enhanced black level
    val ENHANCED_BLACK_LEVELS = listOf(
        AwolCommand("%3ENBL 0", "Off"),
        AwolCommand("%3ENBL 1", "Low"),
        AwolCommand("%3ENBL 2", "Medium"),
        AwolCommand("%3ENBL 3", "High"),
    )
    val ENHANCED_BLACK_LEVEL_QUERY = AwolCommand("%3ENBL ?", "Enhanced Black Level Status")

    // Motion enhancement. The AWOL Link sheet's Command Set and Response Data
    // tabs disagree on the labels for values 3-5 (Standard/Smooth/Smooth vs.
    // Clear/Standard/Smooth) - these labels follow Response Data, since that's
    // what the projector itself reports back on query.
    val MOTION_ENHANCEMENTS = listOf(
        AwolCommand("%3MOTN 0", "Off"),
        AwolCommand("%3MOTN 1", "Custom"),
        AwolCommand("%3MOTN 2", "Film"),
        AwolCommand("%3MOTN 3", "Clear"),
        AwolCommand("%3MOTN 4", "Standard"),
        AwolCommand("%3MOTN 5", "Smooth"),
    )
    val MOTION_ENHANCEMENT_QUERY = AwolCommand("%3MOTN ?", "Motion Enhancement Status")

    // Gamma
    val GAMMA_OPTIONS = listOf(
        AwolCommand("%3GAMA 0", "2.0"),
        AwolCommand("%3GAMA 1", "2.2"),
        AwolCommand("%3GAMA 2", "2.4"),
        AwolCommand("%3GAMA 3", "BT.1886"),
    )
    val GAMMA_QUERY = AwolCommand("%3GAMA ?", "Gamma Status")

    // Dynamic tone mapping
    val DYNAMIC_TONE_MAPPING_OPTIONS = listOf(
        AwolCommand("%3DYTM 0", "Off"),
        AwolCommand("%3DYTM 1", "Low"),
        AwolCommand("%3DYTM 2", "High"),
    )
    val DYNAMIC_TONE_MAPPING_QUERY = AwolCommand("%3DYTM ?", "Dynamic Tone Mapping Status")

    // Color temperature
    val COLOR_TEMPERATURE_OPTIONS = listOf(
        AwolCommand("%3CLTP 0", "Warm 1"),
        AwolCommand("%3CLTP 1", "Warm 2"),
        AwolCommand("%3CLTP 2", "Standard"),
        AwolCommand("%3CLTP 3", "Cool"),
    )
    val COLOR_TEMPERATURE_QUERY = AwolCommand("%3CLTP ?", "Color Temperature Status")

    // Lens menus - sending the query is what opens the menu on the projector.
    val LENS_SHIFT_MENU = AwolCommand("%3LSMN ?", "Lens Shift")
    val ZOOM_MENU = AwolCommand("%3ZMMN ?", "Zoom")
    val FOCUS_MENU = AwolCommand("%3FCMN ?", "Focus")

    // Aspect ratio. Verified on a Max (firmware Q0718, 2026-10-07): all ten values set fine on an
    // HDMI source with a signal; the AWOL sheet only lists the query. See AspectRatio.kt for when
    // the projector refuses them.
    val ASPECT_RATIO_QUERY = AwolCommand("%3ASPR ?", "Aspect Ratio")
    val ASPECT_RATIOS = listOf(
        AwolCommand("%3ASPR 0", "Auto"),
        AwolCommand("%3ASPR 1", "4:3"),
        AwolCommand("%3ASPR 2", "Zoom"),
        AwolCommand("%3ASPR 3", "16:9"),
        AwolCommand("%3ASPR 4", "21:9"),
        AwolCommand("%3ASPR 5", "32:9"),
    )
    // For a projector with an anamorphic lens fitted; labeled under their own heading, so the
    // short labels are enough here (aspectRatioName gives the full ones).
    val ASPECT_RATIOS_ANAMORPHIC = listOf(
        AwolCommand("%3ASPR 6", "16:9"),
        AwolCommand("%3ASPR 7", "2.39:1"),
        AwolCommand("%3ASPR 8", "1.85:1"),
        AwolCommand("%3ASPR 9", "2.0:1"),
    )

    // Status queries
    val SIGNAL_INFO_QUERY = AwolCommand("%3SINF ?", "Signal Info")
    val FAN_SPEED_QUERY = AwolCommand("%3FANS ?", "Fan Speed")
    val TEMPERATURE_QUERY = AwolCommand("%3TEMP ?", "Temperature")
    val LED_STATUS_QUERY = AwolCommand("%3LEDS ?", "LED Status")
}
