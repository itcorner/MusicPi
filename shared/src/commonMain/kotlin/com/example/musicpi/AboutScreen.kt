package com.example.musicpi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryBadges
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryDetailMode
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.m3.libraryColors
import com.mikepenz.aboutlibraries.ui.compose.m3.style.accentDerivedLicenseHueResolver
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import musicpi.shared.generated.resources.Res
import musicpi.shared.generated.resources.about_text
import musicpi.shared.generated.resources.about_title
import musicpi.shared.generated.resources.arrow_back
import musicpi.shared.generated.resources.back
import musicpi.shared.generated.resources.close
import musicpi.shared.generated.resources.licenses_text
import musicpi.shared.generated.resources.open_source_licenses
import musicpi.shared.generated.resources.open_source_licenses_text
import musicpi.shared.generated.resources.source_code
import musicpi.shared.generated.resources.source_code_text
import musicpi.shared.generated.resources.tunein_credit
import musicpi.shared.generated.resources.version_with_build
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The pages below the settings: back leads from the licenses to About, and from About to the settings. */
enum class SettingsPage {
    Main, About, Licenses;

    val back: SettingsPage get() = if (this == Licenses) About else Main
}

/** Only this app: its version, its source and the licenses of what it is built from. The Pi has its own section. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit) {
    val links = LocalUriHandler.current
    SubPage(stringResource(Res.string.about_title), onBack) { padding ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.size(88.dp).clearAndSetSemantics {}) {
                    drawAppTile(Offset(size.width / 2, size.height / 2), size.minDimension / 2)
                }
                Text("MusicPi", style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(Res.string.version_with_build, AppVersion.NAME, AppVersion.CODE),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Hint(stringResource(Res.string.about_text))
            }
            NavigationRow(
                title = stringResource(Res.string.source_code),
                text = stringResource(Res.string.source_code_text),
                onClick = { links.openUri(SOURCE_URL) },
            )
            NavigationRow(
                title = stringResource(Res.string.open_source_licenses),
                text = stringResource(Res.string.open_source_licenses_text),
                onClick = onOpenLicenses,
            )
            Hint(stringResource(Res.string.tunein_credit))
        }
    }
}

/** Everything the app is built from, with its license, as the licenses require. Only what this platform ships. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    // Made by the build (see aboutLibraries in shared/build.gradle.kts).
    val all by produceLibraries { Res.readBytes("files/aboutlibraries.json").decodeToString() }
    val libraries = remember(all) { all?.let { libs -> Libs(byProject(libs.libraries.filter { shippedHere(it.targets) }), libs.licenses) } }
    SubPage(stringResource(Res.string.open_source_licenses), onBack) { padding ->
        LibrariesContainer(
            libraries = libraries,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
            // The version shown would be the shared code's, not always what the app ends up with.
            badges = LibraryBadges(version = false),
            colors = LibraryDefaults.libraryColors(libraryBackgroundColor = Color.Transparent,
                libraryContentColor = MaterialTheme.colorScheme.onSurface,
                dialogBackgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            // The license chips' colours follow the phone's dark mode unless told otherwise; the app can have its own
            // (Settings > Appearance), and light chips on the light theme were hard to read.
            // Transparent rows: the app's background runs on to the end of the page, without a band of the theme's
            // surface colour where the list ends.
            variantColors = LibraryDefaults.m3VariantColors(
                headerBackground = Color.Transparent,
                rowBackground = Color.Transparent,
                rowExpandedBackground = Color.Transparent,
                licenseHueResolver = accentDerivedLicenseHueResolver(isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f),
            ),
            detailMode = LibraryDetailMode.Dialog,
            licenseDialogConfirmText = stringResource(Res.string.close),
            header = {
                item {
                    Text(
                        stringResource(Res.string.licenses_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            },
        )
    }
}

/**
 * Whether a library with these targets (from the build: `android`, `metadata` for the shared code iOS is built from,
 * `ios` for what is described by hand) ends up in the app on this platform.
 */
internal fun shippedHere(targets: Set<String>, ios: Boolean = runsOnIos): Boolean =
    targets.isEmpty() || if (ios) "ios" in targets || "metadata" in targets else "android" in targets

/** True in the iOS app, false in the Android app. */
internal expect val runsOnIos: Boolean

/** A page below the settings with a title and a way back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            FadingTopBar {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { ScreenTitle(title) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(Res.drawable.arrow_back), contentDescription = stringResource(Res.string.back))
                        }
                    },
                )
            }
        },
        content = content,
    )
}

private const val SOURCE_URL = "https://github.com/itcorner/MusicPi"

@Preview
@Composable
private fun AboutScreenPreview() {
    MusicPiTheme { AboutScreen(onBack = {}, onOpenLicenses = {}) }
}
