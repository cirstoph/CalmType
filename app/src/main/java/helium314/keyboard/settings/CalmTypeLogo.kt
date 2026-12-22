// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import helium314.keyboard.latin.R

@Composable
fun CalmTypeLogo(
    modifier: Modifier = Modifier,
    contentDescription: String?,
) {
    Box(modifier) {
        Image(
            painter = painterResource(R.drawable.ic_calmtype_logo_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primaryContainer),
        )
        Image(
            painter = painterResource(R.drawable.ic_calmtype_logo_foreground),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
        )
    }
}
