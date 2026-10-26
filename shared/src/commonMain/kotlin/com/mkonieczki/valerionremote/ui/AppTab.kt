package com.mkonieczki.valerionremote.ui

enum class AppTab(val label: String) {
    Remote("Remote"),
    Picture("Picture"),
    Advanced("Advanced"),
    // Short: the label has to fit the navigation rail's width on the unfolded screen, where
    // "Lens & Status" was clipped at the left edge.
    LensStatus("Status"),
    Settings("Settings"),
}
