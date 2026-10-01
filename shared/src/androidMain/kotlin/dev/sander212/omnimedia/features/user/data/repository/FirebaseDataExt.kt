package dev.sander212.omnimedia.features.user.data.repository

import dev.gitlive.firebase.storage.Data

// Реалізація для Android
actual fun ByteArray.toFirebaseData(): Data {
    return Data(this)
}