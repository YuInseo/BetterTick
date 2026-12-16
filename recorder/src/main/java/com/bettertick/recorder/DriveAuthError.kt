package com.bettertick.recorder

internal fun isDriveClientRegistrationError(message: String?): Boolean =
    message?.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) == true
