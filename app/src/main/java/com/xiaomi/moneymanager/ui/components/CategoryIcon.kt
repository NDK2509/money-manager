package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.ui.theme.color

fun categoryIconForKey(iconKey: String): ImageVector = when (iconKey) {
    "food" -> Icons.Rounded.Restaurant
    "coffee" -> Icons.Rounded.LocalCafe
    "transport" -> Icons.Rounded.DirectionsCar
    "flight" -> Icons.Rounded.Flight
    "shopping" -> Icons.Rounded.ShoppingBag
    "gift" -> Icons.Rounded.CardGiftcard
    "bills" -> Icons.AutoMirrored.Rounded.ReceiptLong
    "phone" -> Icons.Rounded.PhoneAndroid
    "entertainment" -> Icons.Rounded.Movie
    "gaming" -> Icons.Rounded.SportsEsports
    "music" -> Icons.Rounded.MusicNote
    "health" -> Icons.Rounded.Favorite
    "fitness" -> Icons.Rounded.FitnessCenter
    "education" -> Icons.Rounded.School
    "work" -> Icons.Rounded.Work
    "housing" -> Icons.Rounded.Home
    "pets" -> Icons.Rounded.Pets
    "savings" -> Icons.Rounded.Savings
    "laundry" -> Icons.Rounded.LocalLaundryService
    "grocery" -> Icons.Rounded.LocalGroceryStore
    "drinks" -> Icons.Rounded.LocalBar
    "fuel" -> Icons.Rounded.LocalGasStation
    "motorbike" -> Icons.Rounded.TwoWheeler
    "parking" -> Icons.Rounded.LocalParking
    "clothes" -> Icons.Rounded.Checkroom
    "beauty" -> Icons.Rounded.ContentCut
    "cleaning" -> Icons.Rounded.CleaningServices
    "electricity" -> Icons.Rounded.Bolt
    "water" -> Icons.Rounded.WaterDrop
    "wifi" -> Icons.Rounded.Wifi
    "medicine" -> Icons.Rounded.Medication
    "baby" -> Icons.Rounded.ChildCare
    "repair" -> Icons.Rounded.Build
    "books" -> Icons.AutoMirrored.Rounded.MenuBook
    "hotel" -> Icons.Rounded.Hotel
    "charity" -> Icons.Rounded.VolunteerActivism
    else -> Icons.Rounded.Category
}

fun ExpenseCategory.icon(): ImageVector = categoryIconForKey(iconKey)

fun PaymentWallet.icon(): ImageVector = when (this) {
    PaymentWallet.CASH -> Icons.Rounded.Payments
    PaymentWallet.BANK_CARD -> Icons.Rounded.AccountBalance
    PaymentWallet.E_WALLET -> Icons.Rounded.AccountBalanceWallet
    PaymentWallet.CREDIT_CARD -> Icons.Rounded.CreditCard
}

@Composable
fun CategoryBadge(
    category: ExpenseCategory,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val catColor = category.color()
    val badgeShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .background(catColor.copy(alpha = 0.14f))
            .border(1.dp, catColor.copy(alpha = 0.22f), badgeShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon(),
            contentDescription = category.displayName,
            tint = catColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun MonthSwitcherPill(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous month",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Next month",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun ExpenseRowCard(
    expense: Expense,
    currency: CurrencyConfig,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val walletColor = expense.wallet.color()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryBadge(category = expense.category)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (expense.recurringRuleId != null) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = "Recurring",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(walletColor)
                    )
                    val subtitle = buildString {
                        append(expense.wallet.displayName)
                        append(" • ")
                        append(expense.category.displayName.substringBefore(" &"))
                        if (expense.note.isNotBlank()) {
                            append(" • ")
                            append(expense.note)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "-${MoneyFormatter.format(expense.amountCents, currency)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete expense",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
