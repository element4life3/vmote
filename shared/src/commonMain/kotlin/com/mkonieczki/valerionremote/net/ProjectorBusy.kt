package com.mkonieczki.valerionremote.net

import kotlinx.io.IOException

/**
 * The projector let the connection in but never greeted it: another device or app holds its one
 * session. Observed on the Visionmaster Max (2026-10-26): a second connection is accepted, gets
 * no "PJLINK" greeting while the first stays open, and is greeted the moment the first closes. It
 * stays this way during warm-up too: from standby, every connection was greeted at once.
 */
class ProjectorBusyException : IOException("Projector is busy with another connection")
