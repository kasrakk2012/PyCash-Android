package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.ui.components.FormattedAmountField
import com.example.ui.components.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun CurrencyScreen(
    language: AppLanguage,
    rates: Map<CurrencyCode, CurrencyRate>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    val sortedRates = remember(rates) { rates.values.sortedBy { it.code.code } }
    val hasLive = sortedRates.any { it.isLive }
    val lastUpdatedText = sortedRates.firstOrNull()?.updatedAtText ?: "-"

    // Interactive Currency Converter (extra feature!)
    var convertInput by rememberSaveable { mutableStateOf("100") }
    var fromCurrency by rememberSaveable { mutableStateOf(CurrencyCode.USD.code) }
    var toCurrency by rememberSaveable { mutableStateOf(CurrencyCode.IRR.code) }
    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }

    val fromCode = CurrencyCode.fromCode(fromCurrency)
    val toCode = CurrencyCode.fromCode(toCurrency)
    val parsedInput = NumberFormatter.parseAmount(convertInput) ?: 0.0
    val convertedVal = NumberFormatter.convertCurrency(parsedInput, fromCode, toCode, rates)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // Interactive Converter Card
            item {
                GlassCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, tint = ext.aiAccent)
                            Text(s.converterTitle, style = MaterialTheme.typography.titleMedium)
                        }

                        FormattedAmountField(
                            value = convertInput,
                            onValueChange = { convertInput = it },
                            label = "${s.convertAmount} (${fromCode.code})",
                            accentColor = ext.aiAccent,
                            modifier = Modifier.testTag("converter_amount_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { fromExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("${fromCode.flag} ${fromCode.code}", maxLines = 1)
                                }
                                DropdownMenu(expanded = fromExpanded, onDismissRequest = { fromExpanded = false }) {
                                    CurrencyCode.entries.forEach { code ->
                                        DropdownMenuItem(
                                            text = { Text("${code.flag} ${code.code} — ${code.displayName(language)}") },
                                            onClick = { fromCurrency = code.code; fromExpanded = false }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    val tmp = fromCurrency
                                    fromCurrency = toCurrency
                                    toCurrency = tmp
                                }
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap currencies", tint = ext.info)
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { toExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("${toCode.flag} ${toCode.code}", maxLines = 1)
                                }
                                DropdownMenu(expanded = toExpanded, onDismissRequest = { toExpanded = false }) {
                                    CurrencyCode.entries.forEach { code ->
                                        DropdownMenuItem(
                                            text = { Text("${code.flag} ${code.code} — ${code.displayName(language)}") },
                                            onClick = { toCurrency = code.code; toExpanded = false }
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = ext.income.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${NumberFormatter.formatMoney(convertedVal, toCode, emptyMap(), showSymbol = false)} ${toCode.symbol}",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ext.income,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            // Source & Refresh Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = (if (hasLive) ext.income else ext.loan).copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (hasLive) s.liveSourceLabel else s.fallbackSourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasLive) ext.income else ext.loan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${s.lastUpdate}: $lastUpdatedText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("refresh_rates_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(s.refreshRates)
                    }
                }
            }

            // Live Rates List
            items(sortedRates, key = { it.code.code }) { rate ->
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(rate.code.flag, style = MaterialTheme.typography.headlineSmall)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rate.code.code,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = rate.code.displayName(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${NumberFormatter.formatInteger(rate.priceToman)} ${s.tomanUnit}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ext.income
                            )
                            Text(
                                text = if (rate.isLive) "LIVE" else "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rate.isLive) ext.income else ext.loan
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
