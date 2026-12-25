package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.tr
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode

@Composable
fun OnboardingFlow(
    selectedLang: AppLanguage,
    onSelectLang: (AppLanguage) -> Unit,
    onComplete: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0 = language, 1 = privacy, 2..4 = 3-step tour
    val s = tr()
    val pal = LocalUltraPalette.current

    ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            AnimatedContent(targetState = step, label = "onboarding_step") { current ->
                when (current) {
                    0 -> Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pal.primaryDim),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Bolt, contentDescription = null, tint = pal.secondary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = s.appName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = pal.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onComplete,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_skip")
                            ) {
                                Text(s.skip, color = pal.textSecondary)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = s.welcomeTitle,
                            style = MaterialTheme.typography.displayMedium,
                            color = pal.text
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.welcomeSubtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = pal.textSecondary
                        )
                        Spacer(Modifier.height(16.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(AppLanguage.entries) { lang ->
                                val isSelected = lang == selectedLang
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 64.dp)
                                        .clickable { onSelectLang(lang) }
                                        .testTag("lang_${lang.code}"),
                                    color = if (isSelected) pal.primaryDim else pal.card,
                                    shape = pal.cardShape,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) pal.primary else pal.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = lang.flag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) pal.secondary else pal.textSecondary
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = lang.nativeName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = pal.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = pal.secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        UltraPrimaryButton(
                            text = s.continueText,
                            onClick = { step = 1 },
                            testTag = "onboarding_continue_lang",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    1 -> Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onComplete, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(s.skip, color = pal.textSecondary)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(pal.primaryDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = pal.secondary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(
                                text = s.privacyTitle,
                                style = MaterialTheme.typography.displayMedium,
                                color = pal.text,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = s.privacyBody,
                                style = MaterialTheme.typography.bodyLarge,
                                color = pal.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(20.dp))
                            UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, doubleBorder = true) {
                                PrivacyBullet(s.privacyBullet1)
                                Spacer(Modifier.height(10.dp))
                                PrivacyBullet(s.privacyBullet2)
                                Spacer(Modifier.height(10.dp))
                                PrivacyBullet(s.privacyBullet3)
                                Spacer(Modifier.height(10.dp))
                                PrivacyBullet(s.privacyBullet4)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        UltraPrimaryButton(
                            text = s.continueText,
                            onClick = { step = 2 },
                            testTag = "onboarding_continue_privacy",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        val tourIndex = current - 2
                        val icon = when (tourIndex) {
                            0 -> Icons.Outlined.TouchApp
                            1 -> Icons.Outlined.Bolt
                            else -> Icons.Outlined.SportsEsports
                        }
                        val title = when (tourIndex) {
                            0 -> s.tourTitle1
                            1 -> s.tourTitle2
                            else -> s.tourTitle3
                        }
                        val body = when (tourIndex) {
                            0 -> s.tourBody1
                            1 -> s.tourBody2
                            else -> s.tourBody3
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${s.stepLabel} ${tourIndex + 1} / 3",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = pal.secondary
                                )
                                TextButton(onClick = onComplete, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(s.skip, color = pal.textSecondary)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(100.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(pal.primaryDim),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = pal.secondary,
                                        modifier = Modifier.size(46.dp)
                                    )
                                }
                                Spacer(Modifier.height(22.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = pal.text,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = pal.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Spacer(Modifier.height(22.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(3) { i ->
                                        Box(
                                            modifier = Modifier
                                                .height(6.dp)
                                                .width(if (i == tourIndex) 28.dp else 8.dp)
                                                .clip(CircleShape)
                                                .background(if (i == tourIndex) pal.primary else pal.border)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            UltraPrimaryButton(
                                text = if (tourIndex < 2) s.continueText else s.getStarted,
                                onClick = { if (tourIndex < 2) step++ else onComplete() },
                                testTag = "onboarding_tour_next",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    val pal = LocalUltraPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(pal.primaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = pal.secondary, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = pal.text)
    }
}
