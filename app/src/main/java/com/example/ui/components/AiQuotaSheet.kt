package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiUsageSnapshot
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiQuotaSheet(
    usage: AiUsageSnapshot,
    onRefresh: () -> Unit,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showResetConfirm by remember { mutableStateOf(false) }

    val nf = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr-TR")) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("tr-TR")) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text("AI Kullanım & Kota", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Cihazındaki gerçek istek ve token takibi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_ai_quota_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Yenile"
                    )
                }
            }

            // Honest platform limitation banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sunucu tarafındaki kalan kota limiti doğrudan uygulamaya gönderilmez; bu panel cihazındaki gerçek AI isteklerini, hızını, kullanılan modelleri ve yanıt token miktarını ölçer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Quota / rate status card
            if (usage.quotaErrorsToday > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VitalityCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Kota uyarısı",
                            tint = VitalityCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Bugün ${usage.quotaErrorsToday} kez kota / yoğunluk uyarısı alındı",
                                style = MaterialTheme.typography.titleSmall,
                                color = VitalityCrimson
                            )
                            val errTime = if (usage.lastQuotaErrorTimeMs > 0L) {
                                timeFmt.format(Date(usage.lastQuotaErrorTimeMs))
                            } else ""
                            if (usage.lastQuotaErrorMessage.isNotBlank()) {
                                Text(
                                    text = "${if (errTime.isNotBlank()) "$errTime · " else ""}${usage.lastQuotaErrorMessage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ExperienceEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ExperienceEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Sorun yok",
                            tint = ExperienceEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Bugün kota veya hız sınırı hatası yaşanmadı.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ExperienceEmerald
                        )
                    }
                }
            }

            // 2x2 Key Metrics
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                UsageMetricCard(
                    label = "BUGÜN İSTEK",
                    value = nf.format(usage.requestsToday),
                    subtext = usage.todayKey.ifBlank { "Bugün" },
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                UsageMetricCard(
                    label = "BU AY İSTEK",
                    value = nf.format(usage.requestsThisMonth),
                    subtext = usage.monthKey.ifBlank { "Bu ay" },
                    accent = CriticalGold,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                UsageMetricCard(
                    label = "SON 1 DAKİKA",
                    value = "${usage.requestsLastMinute} istek",
                    subtext = "Anlık çağrı hızı",
                    accent = if (usage.requestsLastMinute >= 8) VitalityCrimson else ExperienceEmerald,
                    modifier = Modifier.weight(1f)
                )
                val tokenText = if (usage.hasTokenMetadata) nf.format(usage.tokensToday) else "—"
                val tokenSub = if (usage.hasTokenMetadata) {
                    "G:${nf.format(usage.promptTokensToday)} / Ç:${nf.format(usage.outputTokensToday)}"
                } else {
                    "Henüz veri gelmedi"
                }
                UsageMetricCard(
                    label = "TOKEN (BUGÜN)",
                    value = tokenText,
                    subtext = tokenSub,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Model Breakdown
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("MODEL KULLANIMI (BUGÜN)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    UsageRow("Ana Model (gemini-4-hydrogen)", "${nf.format(usage.primaryCallsToday)} istek")
                    UsageRow("Yedek Model (gemini-3.5-flash-lite)", "${nf.format(usage.fallbackCallsToday)} istek")
                    val lastUsed = if (usage.lastRequestTimeMs > 0L) {
                        "${usage.lastModelUsed.ifBlank { "—" }} • ${timeFmt.format(Date(usage.lastRequestTimeMs))}"
                    } else "Henüz çağrı yok"
                    UsageRow("Son Kullanım", lastUsed)
                }
            }

            // Lifetime Totals
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("GENEL TOPLAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    UsageRow("Toplam İstek", nf.format(usage.requestsTotal))
                    UsageRow("Aylık Token", if (usage.hasTokenMetadata) nf.format(usage.tokensThisMonth) else "—")
                    UsageRow("Toplam Token", if (usage.hasTokenMetadata) nf.format(usage.tokensTotal) else "—")
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_ai_usage_button")
                ) {
                    Text("Sayaçları Sıfırla", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("close_ai_quota_button")
                ) {
                    Text("Kapat", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sayaçları Sıfırla", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Bu cihazda tutulan yerel AI kullanım ve token sayaçları sıfırlanacak. Oyun kayıtların etkilenmez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetStats()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_reset_ai_usage_button")
                ) {
                    Text("Sıfırla", color = VitalityCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun UsageMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
            Text(subtext, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UsageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
