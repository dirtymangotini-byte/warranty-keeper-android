package com.mangotini.warranty.photo

sealed interface PhotoOutcome {
    data class Saved(val fileName: String) : PhotoOutcome
    data object Cancelled : PhotoOutcome
    data class Failed(val message: String) : PhotoOutcome
}

/** The edit screen asks for a photo; the real app uses system apps, tests use a fake. */
interface PhotoHandler {
    fun takePhoto(onResult: (PhotoOutcome) -> Unit)
    fun pickPhoto(onResult: (PhotoOutcome) -> Unit)
}
