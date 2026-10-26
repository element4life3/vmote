package com.mkonieczki.valerionremote.net

import kotlinx.io.IOException

/** The projector wants an AWOL Link security code and none is set (see SecurityCode.kt). */
class ProjectorSecurityCodeNeededException : IOException("Projector needs its security code")

/** The projector rejected the security code ("PJLINK ERRA"). */
class ProjectorSecurityCodeWrongException : IOException("Projector rejected the security code")
