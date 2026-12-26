package com.fernandoyz.lottie.presentation.about

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.ui.theme.LottieTheme

/** An open-source library shipped in the app; the names are product names and are not translated. */
data class OpenSourceLibrary(val name: String, @StringRes val licence: Int)

/**
 * Direct dependencies from gradle/libs.versions.toml (plus the Kotlin libraries they bring), all Apache 2.0,
 * the Solar icons (design S1), whose CC BY 4.0 licence requires this attribution,
 * and the bundled Fraunces and Nunito fonts (SIL Open Font License 1.1).
 */
val openSourceLibraries = listOf(
    OpenSourceLibrary("Solar Icons, 480 Design", R.string.about_licence_solar_icons),
    OpenSourceLibrary("Fraunces, The Fraunces Project Authors", R.string.about_licence_ofl_fonts),
    OpenSourceLibrary("Nunito, The Nunito Project Authors", R.string.about_licence_ofl_fonts),
    OpenSourceLibrary("AndroidX Core, Activity, Fragment, Lifecycle, Navigation", R.string.about_licence_apache),
    OpenSourceLibrary("AndroidX Biometric", R.string.about_licence_apache),
    OpenSourceLibrary("Jetpack Compose", R.string.about_licence_apache),
    OpenSourceLibrary("Material 3", R.string.about_licence_apache),
    OpenSourceLibrary("Room", R.string.about_licence_apache),
    OpenSourceLibrary("DataStore", R.string.about_licence_apache),
    OpenSourceLibrary("WorkManager", R.string.about_licence_apache),
    OpenSourceLibrary("Kotlin, kotlinx.coroutines", R.string.about_licence_apache),
    OpenSourceLibrary("kotlinx.serialization", R.string.about_licence_apache),
)

/** Why each permission is used, in the order the app asks for them. */
private val permissionReasons = listOf(
    R.string.about_permission_notifications,
    R.string.about_permission_alarms,
    R.string.about_permission_boot,
    R.string.about_permission_lock,
    R.string.about_permission_internet,
)

/** v01-readiness S9: "Acerca de" as a full-screen dialog over Settings, so it needs no navigation route. */
@Composable
fun AboutDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) { appVersionName(context) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AboutScreen(versionName = versionName, onClose = onClose)
    }
}

/** Version, privacy note, permissions and open-source licences. Stateless. */
@Composable
fun AboutScreen(versionName: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_solar_close_circle_linear), contentDescription = stringResource(R.string.action_close))
                }
            }
            Text(
                text = stringResource(R.string.about_version, versionName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()
            SectionTitle(R.string.privacy_title)
            Text(stringResource(R.string.about_privacy_body), style = MaterialTheme.typography.bodyLarge)

            SectionTitle(R.string.about_permissions_title)
            permissionReasons.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }

            HorizontalDivider()
            SectionTitle(R.string.about_libraries_title)
            openSourceLibraries.forEach { library ->
                // One merged node per library: TalkBack reads the name and its licence together.
                Column(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(library.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = stringResource(library.licence),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}

/** The installed versionName; empty if the package cannot be read, which does not happen for the app itself. */
internal fun appVersionName(context: Context): String = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    info.versionName.orEmpty()
} catch (e: PackageManager.NameNotFoundException) {
    ""
}

@Preview(showBackground = true)
@Composable
private fun AboutScreenPreview() {
    LottieTheme { AboutScreen(versionName = "1.0", onClose = {}) }
}
