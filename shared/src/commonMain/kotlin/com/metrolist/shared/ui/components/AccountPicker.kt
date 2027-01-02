package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.shared.ui.components.controls.RadioButton
import com.metrolist.shared.ui.components.controls.lensGroupRow
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.lens.usesLensLook

@Composable
fun AccountPickerList(
    accounts: List<AccountsListResponse.Account>,
    selectedAccount: AccountsListResponse.Account?,
    onAccountSelected: (AccountsListResponse.Account) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (usesLensLook()) 0.dp else 8.dp),
    ) {
        accounts.forEachIndexed { index, account ->
            val isSelected = selectedAccount == account
            AccountPickerItem(
                modifier =
                    if (usesLensLook()) {
                        Modifier.lensGroupRow(index == 0, index == accounts.lastIndex, dividerInset = 64.dp)
                    } else {
                        Modifier
                    },
                account = account,
                isSelected = isSelected,
                onClick = { onAccountSelected(account) },
            )
        }
    }
}

@Composable
private fun AccountPickerItem(
    account: AccountsListResponse.Account,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lens = usesLensLook()
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = if (lens) RectangleShape else RoundedCornerShape(12.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (lens) {
                        Color.Transparent
                    } else if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (account.thumbnailUrl != null) {
                AsyncImage(
                    url = account.thumbnailUrl,
                    modifier = Modifier.size(40.dp).clip(CircleShape),
                    shape = CircleShape,
                )
            } else {
                Spacer(Modifier.size(40.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = account.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                account.channelHandle?.let { handle ->
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                account.byline?.let { byline ->
                    Text(
                        text = byline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            RadioButton(selected = isSelected, onClick = null)
        }
    }
}
