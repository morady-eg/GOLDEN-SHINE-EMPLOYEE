package com.goldenshine.employee.domain

/**
 * 119: the mandatory-update gate.
 *
 * The Flutter app this one replaces stopped working when a required build was published — deleting the
 * row brought it back on the next open (3 December 2026). The Kotlin rebuild kept the card and lost
 * that behaviour: `required` only changed a line of text, so a technician could ignore it and check in
 * on a build the company had declared unusable.
 *
 * This is the one rule the whole gate hangs on, kept pure so it can be tested without a screen or a
 * server: a published row locks the app only when it is both required and newer than what is installed.
 * A row that is newer but optional is still just a card, and a row that is not newer never locks —
 * offering a downgrade would be a button that does nothing.
 */
fun forcedUpdateFor(
    update: AppUpdateRow?,
    installedBuild: Int,
): AppUpdateRow? = update?.takeIf { it.required && it.isNewerThan(installedBuild) }

/**
 * Which published artifact this installed app may be offered.
 *
 * 16 Dec 2026, his rule: a row is only an update for the app it was built for. The file name in `url`
 * is the one field that says which artifact a row points at, so it is matched against the prefix of
 * the installed package: the preview package (`…employee.preview`) is served the `goldenshine-demo-`
 * files, and the live package (`com.goldenshine.golden_shine_app`) the `goldenshine-tech-` ones.
 *
 * Anything else — an unknown package, a url with no file name, a name that matches no prefix — is
 * **no update at all**. The rule fails toward no card, never toward a card that offers a package
 * Android would refuse to install over this one.
 */
fun updatePrefixFor(applicationId: String): String? =
    when {
        applicationId.endsWith(".preview") -> "goldenshine-demo-"
        applicationId == "com.goldenshine.golden_shine_app" -> "goldenshine-tech-"
        else -> null
    }

/** True only when the row's file name carries this app's own prefix. */
fun updateAppliesTo(
    url: String,
    applicationId: String,
): Boolean {
    val prefix = updatePrefixFor(applicationId) ?: return false
    val file =
        url
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('/')
            .trim()
    return file.isNotEmpty() && file.startsWith(prefix)
}

/** The row as this app may see it: a row for another package is the same as no row. */
fun updateForThisApp(
    update: AppUpdateRow?,
    applicationId: String,
): AppUpdateRow? = update?.takeIf { updateAppliesTo(it.url, applicationId) }
