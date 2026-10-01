package dev.sander212.omnimedia.features.user.data.repository

import dev.gitlive.firebase.storage.Data
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create

@OptIn(ExperimentalForeignApi::class)
actual fun ByteArray.toFirebaseData(): Data {
    val nsData = if (this.isEmpty()) {
        NSData()
    } else {
        this.usePinned { pinned ->
            NSData.create(
                bytes = pinned.addressOf(0),
                length = this.size.toULong()
            )
        }
    }
    return Data(nsData)
}