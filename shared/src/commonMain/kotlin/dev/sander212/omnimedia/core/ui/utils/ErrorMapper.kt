package dev.sander212.omnimedia.core.ui.utils

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

@Composable
fun mapErrorMessage(rawMessage: String?): String {
    if (rawMessage == null) return ""

    return when (rawMessage) {
        "Invalid email format" -> stringResource(Res.string.error_invalid_email)
        "Passwords do not match" -> stringResource(Res.string.error_passwords_mismatch)
        "Password must be at least 6 characters" -> stringResource(Res.string.error_password_length)
        "Password must start with an uppercase letter" -> stringResource(Res.string.error_password_uppercase)
        "Password must contain at least one digit" -> stringResource(Res.string.error_password_digit)
        "Fields cannot be empty" -> stringResource(Res.string.error_empty_fields)
        "Please enter your current password" -> stringResource(Res.string.error_empty_fields)
        "Google verification failed" -> stringResource(Res.string.error_google_sign_in)
        "Current password is incorrect" -> stringResource(Res.string.error_current_password_incorrect)
        "New password must be different" -> stringResource(Res.string.error_same_password)
        "Please verify your email address first." -> stringResource(Res.string.error_verify_email_first)
        "Avatar decode failed" -> stringResource(Res.string.error_avatar_decode)
        "Avatar upload failed" -> stringResource(Res.string.error_avatar_upload)
        "Profile update failed" -> stringResource(Res.string.error_profile_update)
        else -> {
            val lower = rawMessage.lowercase()
            when {
                lower.contains("already in use") || lower.contains("email-already-in-use") ->
                    stringResource(Res.string.error_email_in_use)

                lower.contains("invalid credential") || lower.contains("invalid-credential") ||
                        lower.contains("wrong password") || lower.contains("user not found") ||
                        lower.contains("user-not-found") || lower.contains("auth credential is incorrect") ||
                        lower.contains("malformed or has expired") ->
                    stringResource(Res.string.error_invalid_credentials)

                lower.contains("badly formatted") || lower.contains("invalid-email") ->
                    stringResource(Res.string.error_invalid_email)

                lower.contains("google play services") ->
                    stringResource(Res.string.error_google_play_services)

                lower.contains("google sign-in") ->
                    stringResource(Res.string.error_google_sign_in)

                (lower.contains("storage") || lower.contains("avatar") || lower.contains("bucket") || lower.contains("object")) &&
                        (lower.contains("not authorized") || lower.contains("unauthorized") ||
                                lower.contains("permission_denied") || lower.contains("permission-denied") ||
                                lower.contains("permission denied") || lower.contains("forbidden")) ->
                    stringResource(Res.string.error_avatar_permission)

                lower.contains("not authorized") || lower.contains("unauthorized") ||
                        lower.contains("permission_denied") || lower.contains("permission-denied") ||
                        lower.contains("permission denied") || lower.contains("forbidden") ->
                    stringResource(Res.string.error_permission_denied)

                lower.contains("storage") || lower.contains("avatar") || lower.contains("upload") ->
                    stringResource(Res.string.error_avatar_upload)

                lower.contains("network") || lower.contains("timeout") || lower.contains("offline") ||
                        lower.contains("unable to resolve") || lower.contains("socket") ||
                        lower.contains("connection") || lower.contains("dns") ||
                        lower.contains("429") || lower.contains("rate limit") ->
                    stringResource(Res.string.error_network)

                lower.contains("tmdb") || lower.contains("401") || lower.contains("500") ||
                        lower.contains("502") || lower.contains("503") ->
                    stringResource(Res.string.error_loading)

                else -> stringResource(Res.string.error_unknown)
            }
        }
    }
}
