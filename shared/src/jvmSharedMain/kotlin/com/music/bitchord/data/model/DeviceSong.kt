package com.music.bitchord.data.model

/** Local-files-only player: every playable song uses the device's local like store. */
fun Song.usesDeviceLikes(): Boolean = localUri != null

/** Local-files-only player: retained signature for compatibility with callers. */
fun Song.usesDeviceLikes(signedIn: Boolean): Boolean = localUri != null
