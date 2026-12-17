package io.github.sirionero.mycar.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words

/** Where myCar lives outside the app: support, the chat room, and the code. */
internal object MyCarLinks {
    /** A card payment page for giving once, any amount. Its row stays hidden while this is empty. */
    const val PAYMENT_LINK = ""
    /** myCar's Bitcoin address (native SegWit). */
    const val BITCOIN = "bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx"
    const val MATRIX = "https://matrix.to/#/!mf0_mgBd5KqKpc9FfX_wHp1jFCcwAtPrndIn_oGIyMk?via=matrix.org"
    const val SOURCE = "https://github.com/sirionero/mycar"
    const val LICENSE = "$SOURCE/blob/main/LICENSE"
    /** Gearslip, the project myCar is a modified version of. */
    const val UPSTREAM = "https://github.com/twinksoftware/gearslip"
    const val CARS = "$SOURCE/blob/main/CARS.md"

    fun open(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Opens a Bitcoin wallet app on the address (a BIP 21 link); says so when none is installed. */
    fun openBitcoinWallet(context: Context) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("bitcoin:$BITCOIN")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(context, Words.get(R.string.about_no_wallet), Toast.LENGTH_LONG).show()
        }
    }

    fun copyBitcoin(context: Context) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(Words.get(R.string.about_bitcoin_address), BITCOIN))
        Toast.makeText(context, Words.get(R.string.about_bitcoin_copied), Toast.LENGTH_SHORT).show()
    }
}

/** The ways to support myCar: Bitcoin, and card once it's set up. */
@Composable
internal fun DonateRows() {
    val context = LocalContext.current
    val arrow = @Composable {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    var bitcoinOpen by remember { mutableStateOf(false) }
    SettingsRow(
        "Bitcoin",
        Modifier.clickable { bitcoinOpen = true },
        subtitle = stringResource(R.string.about_bitcoin_detail),
        // A cup, as the section is called: "Buy me a coffee".
        icon = ImageVector.vectorResource(R.drawable.sym_local_cafe),
        trailing = arrow,
    )
    if (bitcoinOpen) BitcoinDialog { bitcoinOpen = false }
    if (MyCarLinks.PAYMENT_LINK.isNotEmpty()) {
        SettingsDivider()
        SettingsRow(
            stringResource(R.string.about_give_once),
            Modifier.clickable { MyCarLinks.open(context, MyCarLinks.PAYMENT_LINK) },
            subtitle = stringResource(R.string.about_give_once_detail),
            icon = Icons.Filled.Favorite,
            trailing = arrow,
        )
    }
}

/** The Bitcoin address in full, with ways to pay it from this phone or another device. */
@Composable
internal fun BitcoinDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(ImageVector.vectorResource(R.drawable.sym_local_cafe), contentDescription = null) },
        title = { Text(stringResource(R.string.about_bitcoin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.about_bitcoin_text))
                SelectionContainer {
                    Text(
                        MyCarLinks.BITCOIN,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { MyCarLinks.openBitcoinWallet(context) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.about_bitcoin_open))
                }
                OutlinedButton(onClick = { MyCarLinks.copyBitcoin(context) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.about_bitcoin_copy))
                }
                TextButton(onClick = onDismiss, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.common_close))
                }
            }
        },
    )
}

/** The About section's links: the chat room, the source code, the license, and credits. */
@Composable
internal fun AboutLinkRows() {
    val context = LocalContext.current
    val arrow = @Composable {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SettingsRow(
        stringResource(R.string.about_matrix),
        Modifier.clickable { MyCarLinks.open(context, MyCarLinks.MATRIX) },
        subtitle = stringResource(R.string.about_matrix_detail),
        icon = Icons.AutoMirrored.Filled.Send,
        trailing = arrow,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_source),
        Modifier.clickable { MyCarLinks.open(context, MyCarLinks.SOURCE) },
        subtitle = stringResource(R.string.about_source_detail),
        icon = Icons.Filled.Build,
        trailing = arrow,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_upstream),
        Modifier.clickable { MyCarLinks.open(context, MyCarLinks.UPSTREAM) },
        subtitle = stringResource(R.string.about_upstream_detail),
        icon = Icons.Filled.Info,
        trailing = arrow,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_license),
        Modifier.clickable { MyCarLinks.open(context, MyCarLinks.LICENSE) },
        subtitle = stringResource(R.string.about_license_detail),
        icon = Icons.Filled.Info,
        trailing = arrow,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_voice_credits),
        subtitle = stringResource(R.string.about_voice_credits_detail),
        icon = Icons.Filled.Favorite,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_cert_credits),
        subtitle = stringResource(R.string.about_cert_credits_detail),
        icon = Icons.Filled.Favorite,
    )
    SettingsDivider()
    SettingsRow(
        stringResource(R.string.about_games_credits),
        subtitle = stringResource(R.string.about_games_credits_detail),
        icon = Icons.Filled.Favorite,
    )
}
