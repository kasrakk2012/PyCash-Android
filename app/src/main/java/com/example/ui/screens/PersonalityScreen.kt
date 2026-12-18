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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.FinancialAnalysis
import com.example.model.PersonalityType
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun PersonalityScreen(
    language: AppLanguage,
    analysis: FinancialAnalysis
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    val activeType = analysis.personality

    @Composable
    fun colorFor(t: PersonalityType) = when (t) {
        PersonalityType.NO_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
        PersonalityType.SAVER -> ext.income
        PersonalityType.BIG_SPENDER -> ext.expense
        PersonalityType.RISK_TAKER -> ext.loan
        PersonalityType.BALANCED -> ext.info
        PersonalityType.INVESTOR -> ext.aiAccent
    }

    fun iconFor(t: PersonalityType) = when (t) {
        PersonalityType.NO_DATA -> Icons.Rounded.HourglassEmpty
        PersonalityType.SAVER -> Icons.Rounded.Savings
        PersonalityType.BIG_SPENDER -> Icons.Rounded.ShoppingBag
        PersonalityType.RISK_TAKER -> Icons.Rounded.WarningAmber
        PersonalityType.BALANCED -> Icons.Rounded.Balance
        PersonalityType.INVESTOR -> Icons.Rounded.TrendingUp
    }

    val activeColor = colorFor(activeType)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(activeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconFor(activeType),
                            contentDescription = null,
                            tint = activeColor,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Text(
                        text = s.personalityTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = s.personalityNames[activeType].orEmpty(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = activeColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = s.personalityDescs[activeType].orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (analysis.hasData) {
                        Surface(
                            color = activeColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${s.savingsRate}: ${NumberFormatter.formatPercent(analysis.savingsRate)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = activeColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Show all archetypes for reference
            PersonalityType.entries.filter { it != PersonalityType.NO_DATA }.forEach { type ->
                val isCurrent = type == activeType
                val col = colorFor(type)
                Surface(
                    color = if (isCurrent) col.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(col.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconFor(type), contentDescription = null, tint = col)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.personalityNames[type].orEmpty(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isCurrent) col else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.personalityDescs[type].orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isCurrent) {
                            Icon(Icons.Rounded.Psychology, contentDescription = null, tint = col)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
