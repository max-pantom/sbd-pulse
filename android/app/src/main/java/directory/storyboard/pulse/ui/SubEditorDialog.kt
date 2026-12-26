package directory.storyboard.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import directory.storyboard.pulse.data.BillingCycle
import directory.storyboard.pulse.data.SubCategory
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.ui.theme.PulseLight
import java.time.LocalDate
import java.util.UUID

@Composable
fun SubEditorDialog(
    existing: Subscription?,
    defaultDate: LocalDate?,
    onDismiss: () -> Unit,
    onSave: (Subscription) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    var service by remember(existing) { mutableStateOf(existing?.service.orEmpty()) }
    var plan by remember(existing) { mutableStateOf(existing?.plan.orEmpty()) }
    var domain by remember(existing) { mutableStateOf(existing?.domain.orEmpty()) }
    var amountText by remember(existing) {
        mutableStateOf(existing?.amount?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() }.orEmpty())
    }
    var currency by remember(existing) { mutableStateOf(existing?.currency ?: "NGN") }
    var cycle by remember(existing) { mutableStateOf(existing?.cycle ?: BillingCycle.MONTHLY) }
    var nextDate by remember(existing, defaultDate) {
        mutableStateOf(existing?.nextRenewalDate ?: (defaultDate ?: LocalDate.now()).toString())
    }
    var category by remember(existing) { mutableStateOf(existing?.category ?: SubCategory.AI) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PulseLight.Card,
        title = {
            Text(
                text = if (existing == null) "Add subscription" else "Edit subscription",
                color = PulseLight.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = service,
                    onValueChange = { service = it },
                    label = { Text("Service name") },
                    placeholder = { Text("e.g. Claude, Spotify") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain (for brand logo)") },
                    placeholder = { Text("e.g. claude.ai") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = nextDate,
                        onValueChange = { nextDate = it },
                        label = { Text("Next date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Currency", color = PulseLight.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NGN", "USD", "EUR", "GBP").forEach { cur ->
                        ChipPill(cur, currency == cur) { currency = cur }
                    }
                }

                Text("Billing cycle", color = PulseLight.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillingCycle.entries.forEach { c ->
                        ChipPill(c.label, cycle == c) { cycle = c }
                    }
                }

                Text("Category", color = PulseLight.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubCategory.entries.forEach { cat ->
                        ChipPill(cat.label, category == cat, Color(cat.accentHex)) { category = cat }
                    }
                }

                OutlinedTextField(
                    value = plan,
                    onValueChange = { plan = it },
                    label = { Text("Plan (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(error!!, color = PulseLight.Danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.trim().toDoubleOrNull()
                    val parsedDate = runCatching { LocalDate.parse(nextDate.trim()) }.getOrNull()
                    when {
                        service.isBlank() -> error = "Enter a service name"
                        amt == null || amt < 0 -> error = "Enter a valid amount"
                        parsedDate == null -> error = "Use YYYY-MM-DD for next date"
                        else -> {
                            onSave(
                                Subscription(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    service = service.trim(),
                                    plan = plan.trim(),
                                    domain = domain.trim(),
                                    amount = amt,
                                    currency = currency,
                                    cycle = cycle,
                                    latestChargeDate = existing?.latestChargeDate.orEmpty(),
                                    nextRenewalDate = parsedDate.toString(),
                                    category = category,
                                    note = note.trim()
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PulseLight.TextPrimary, contentColor = Color.White)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (existing != null && onDelete != null) {
                    TextButton(onClick = { onDelete(existing.id) }) {
                        Text("Delete", color = PulseLight.Danger)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = PulseLight.TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun ChipPill(
    label: String,
    selected: Boolean,
    accent: Color = PulseLight.TextPrimary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else PulseLight.ChipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else PulseLight.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
