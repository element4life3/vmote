package com.mkonieczki.valerionremote.net

import kotlinx.io.IOException

/**
 * The projector let the connection in but never greeted it: another device or app holds its one
 * session. Observed on the Visionmaster Max (2026-10-26): a second connection is accepted, gets
 * no "PJLINK" greeting while the first stays open, and is greeted the moment the first closes. It
 * stays this way during warm-up too: from standby, every connection was greeted at once.
 */
class ProjectorBusyException : IOException("Projector is busy with another connection")

/**
 * Something at the saved address is awake and refused the connection (TCP RST, ECONNREFUSED):
 * nothing listens on the AWOL Link port there. Observed on the Visionmaster Max (2026-12-02):
 * on with AWOL Link off it refuses every time, while in standby it doesn't answer at all (a
 * timeout, not this). Another device that took over a stale address refuses the same way, so
 * it doesn't prove AWOL Link is off — only that the projector, if that's it, isn't listening.
 */
class ProjectorRefusedException : IOException("Projector refused the connection")
