package dev.xeroneon.authx.core

/** Static strings shown on the About & licenses screen (kept in core so they are testable). */
object AboutInfo {
    const val LICENSE_NAME = "GNU Affero General Public License v3.0 (AGPL-3.0)"
    const val LICENSE_URL = "https://www.gnu.org/licenses/agpl-3.0.html"
    const val SOURCE_URL_GITHUB = "https://github.com/xeroneon/authx"
    const val SOURCE_URL_FORGEJO = "https://git.xeroneon.dev/xeroneon/authx"
    const val SIMPLE_ICONS_CREDIT =
        "Brand glyph paths from Simple Icons v16.41.0 (CC0-1.0) — see CREDITS.md in the source tree"
    const val PRIVACY_LINE =
        "No INTERNET permission, no accounts, no analytics — codes never leave this device except in files you export."
    const val DESCRIPTION =
        "A private, fully native Android authenticator. Local encrypted vault, TOTP and HOTP codes, autofill and a Quick Settings tile — all offline."
}
