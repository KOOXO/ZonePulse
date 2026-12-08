package com.zonepulse.app.ui.arsenal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TacticalRetryBanner
import com.zonepulse.app.ui.components.TacticalSkeletonCard
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors

@Composable
internal fun MetaOverviewSection(
    listState: LazyListState,
    selectedMode: GameMode,
    selectedRole: MetaRoleFilter,
    catalogData: MetaCatalogUiData,
    metrics: MetaOverviewMetrics,
    watchedWeaponIds: Set<String>,
    onToggleWatchedWeapon: (String) -> Unit,
    weaponPulseVotes: Map<String, Int>,
    onSetWeaponPulseVote: (String, Int) -> Unit,
    weaponComments: Map<String, List<CommunityComment>>,
    onNavigateSection: (MetaSection) -> Unit,
    onOpenWeaponDossier: (String) -> Unit,
    onOpenVault: () -> Unit,
    onOpenTrustSheet: () -> Unit,
    onRetryCatalogSeed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val communityTopWeapons = remember(catalogData.weapons, weaponComments, weaponPulseVotes) {
        rankWeaponsWithCommunityFeedback(
            weapons = catalogData.weapons,
            weaponComments = weaponComments,
            weaponPulseVotes = weaponPulseVotes,
        ).take(3)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TacticalSpacing.screenHorizontal,
            vertical = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(TacticalSpacing.sectionGap),
    ) {
        // 1. Kompakte Meta-Highlights (2x2 Grid)
        item(key = "overview_highlights") {
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
                bracketColor = BrandColors.primary.copy(alpha = 0.7f),
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.meta_overview_highlights_kicker),
                    titleColor = BrandColors.primary,
                ) {
                    StatusPill(
                        text = catalogData.activePatchLabel,
                        containerColor = TacticalPalette.amberTint,
                        borderColor = TacticalPalette.amberBorder,
                        contentColor = ZonePulseColors.amber,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverviewHighlightTile(
                        kicker = stringResource(R.string.meta_overview_metric_mode_patch),
                        value = selectedMode.label,
                        subtitle = if (selectedMode == GameMode.Dmz && metrics.rankedPickCount == 0) {
                            stringResource(R.string.meta_overview_metric_dmz_sub)
                        } else {
                            stringResource(R.string.meta_overview_metric_picks_sub, metrics.rankedPickCount)
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        accentColor = ZonePulseColors.amber,
                        borderColor = TacticalPalette.amberBorder,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onOpenTrustSheet()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    OverviewHighlightTile(
                        kicker = stringResource(R.string.meta_overview_metric_patches),
                        value = "${metrics.buffCount + metrics.nerfCount}",
                        subtitle = stringResource(
                            R.string.meta_overview_metric_patches_sub,
                            metrics.buffCount,
                            metrics.nerfCount,
                        ),
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accentColor = ZonePulseColors.signal,
                        borderColor = TacticalPalette.signalBorder,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.PATCH_RADAR)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverviewHighlightTile(
                        kicker = stringResource(R.string.meta_overview_metric_loadouts),
                        value = "${metrics.buildCount}",
                        subtitle = stringResource(
                            R.string.meta_overview_metric_loadouts_sub,
                            metrics.buildCount,
                            metrics.favoriteBuildCountForMode,
                        ),
                        icon = Icons.Rounded.Construction,
                        accentColor = BrandColors.primary,
                        borderColor = BrandColors.primaryBorder,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.LOADOUTS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    OverviewHighlightTile(
                        kicker = stringResource(R.string.meta_overview_metric_vault),
                        value = "${metrics.vaultCount}",
                        subtitle = stringResource(
                            R.string.meta_overview_metric_vault_sub,
                            metrics.vaultCount,
                            metrics.watchedWeaponCount,
                        ),
                        icon = Icons.Rounded.Inventory2,
                        accentColor = ZonePulseColors.gold,
                        borderColor = TacticalPalette.goldBorder,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onOpenVault()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // 2. Schnelle Verknüpfungen zu Waffen, Loadouts, Patch-Radar & Tresor
        item(key = "overview_shortcuts") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_overview_shortcuts_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverviewQuickActionButton(
                        label = stringResource(
                            R.string.meta_overview_shortcut_weapons,
                            catalogData.verifiedWeaponCount,
                        ),
                        icon = Icons.Rounded.Shield,
                        accentColor = ZonePulseColors.amber,
                        containerColor = TacticalPalette.amberTint,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.WEAPONS)
                        },
                    )
                    OverviewQuickActionButton(
                        label = stringResource(
                            R.string.meta_overview_shortcut_loadouts,
                            metrics.buildCount,
                        ),
                        icon = Icons.Rounded.Construction,
                        accentColor = BrandColors.primary,
                        containerColor = BrandColors.primaryTint,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.LOADOUTS)
                        },
                    )
                    OverviewQuickActionButton(
                        label = stringResource(
                            R.string.meta_overview_shortcut_patches,
                            catalogData.patchChanges.size,
                        ),
                        icon = Icons.Rounded.Newspaper,
                        accentColor = ZonePulseColors.gold,
                        containerColor = TacticalPalette.goldTint,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.PATCH_RADAR)
                        },
                    )
                    OverviewQuickActionButton(
                        label = stringResource(
                            R.string.meta_overview_shortcut_vault,
                            metrics.vaultCount,
                        ),
                        icon = Icons.Rounded.Inventory2,
                        accentColor = ZonePulseColors.signal,
                        containerColor = TacticalPalette.signalTint,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onOpenVault()
                        },
                    )
                }
            }
        }

        // 3. Top-5-Waffen (with ZP Score, Community Pulse, Loading & Seed-Retry State)
        if (!catalogData.isFromRoom || selectedMode != GameMode.Dmz || catalogData.rankedWeapons.isNotEmpty()) {
            item(key = "overview_top5") {
                AnimatedContent(
                    targetState = Triple(selectedMode, selectedRole, catalogData.bootstrapState),
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                    },
                    label = "MetaTopWeaponsTransition",
                ) { (targetMode, targetRole, bootstrapState) ->
                    when {
                        !catalogData.isFromRoom && bootstrapState is CatalogBootstrapState.Failed -> {
                            TacticalCard(
                                borderColor = TrustSemanticColors.revokedBorder,
                                bracketColor = TrustSemanticColors.revokedRed,
                            ) {
                                TacticalCardHeader(
                                    title = stringResource(
                                        R.string.dashboard_meta_kicker,
                                        targetMode.label.uppercase(),
                                    ),
                                    titleColor = TrustSemanticColors.revokedRed,
                                    badge = {},
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.dashboard_meta_error_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TrustSemanticColors.revokedRed,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                TacticalRetryBanner(
                                    message = stringResource(
                                        R.string.dashboard_meta_error_desc,
                                        bootstrapState.reason,
                                    ),
                                    onRetry = {
                                        performTacticalHaptic(haptic)
                                        onRetryCatalogSeed()
                                    },
                                )
                            }
                        }

                        catalogData.rankedWeapons.isEmpty() && !catalogData.isFromRoom -> {
                            TacticalSkeletonCard()
                        }

                        else -> {
                            MetaTopWeaponsSection(
                                mode = targetMode,
                                role = targetRole,
                                rankedWeapons = catalogData.rankedWeapons,
                                catalogVersion = catalogData.catalogVersion,
                                syncStatus = catalogData.syncSnapshot?.status,
                                watchedWeaponIds = watchedWeaponIds,
                                onToggleWatchedWeapon = onToggleWatchedWeapon,
                                weaponPulseVotes = weaponPulseVotes,
                                onSetWeaponPulseVote = onSetWeaponPulseVote,
                                onSelectWeapon = { ranked -> onOpenWeaponDossier(ranked.weapon.id) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Community-Pulse Highlights Card
        if (communityTopWeapons.isNotEmpty()) {
            item(key = "overview_community_pulse") {
                TacticalCard(
                    borderColor = BrandColors.primaryBorder,
                    bracketColor = BrandColors.primary.copy(alpha = 0.7f),
                ) {
                    TacticalCardHeader(
                        title = stringResource(R.string.meta_overview_pulse_kicker),
                        titleColor = BrandColors.primary,
                    ) {
                        StatusPill(
                            text = stringResource(
                                R.string.meta_overview_pulse_stats,
                                metrics.totalPulseVotes,
                                metrics.totalCommentCount,
                            ),
                            containerColor = BrandColors.primaryTint,
                            borderColor = BrandColors.primaryBorder,
                            contentColor = BrandColors.primary,
                            icon = Icons.Rounded.Forum,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.meta_overview_pulse_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        communityTopWeapons.forEach { weapon ->
                            val commentCount = weaponComments[weapon.id].orEmpty().size
                            Surface(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    onOpenWeaponDossier(weapon.id)
                                },
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${weapon.name} · ${weapon.weaponClass}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatusPill(
                                            text = stringResource(
                                                R.string.meta_weapon_comments_count,
                                                commentCount,
                                            ),
                                            containerColor = ZonePulseColors.surface,
                                            borderColor = ZonePulseColors.borderStrong,
                                            contentColor = if (commentCount > 0) BrandColors.primary else ZonePulseColors.muted,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CommunityPulseBar(
                                            weaponId = weapon.id,
                                            weaponName = weapon.name,
                                            userVotes = weaponPulseVotes,
                                            onSetVote = { vote -> onSetWeaponPulseVote(weapon.id, vote) },
                                            compact = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.meta_weapon_tap_dossier),
                                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                                color = ZonePulseColors.amber,
                                                maxLines = 1,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = ZonePulseColors.amber,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            onNavigateSection(MetaSection.PATCH_RADAR)
                        },
                        modifier = Modifier.align(Alignment.End),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_overview_pulse_open_feedback),
                            color = BrandColors.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = BrandColors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewHighlightTile(
    kicker: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = kicker,
                    style = TacticalType.kicker.copy(fontSize = 8.5.sp, letterSpacing = 0.5.sp),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = TacticalType.telemetry.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OverviewQuickActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = TacticalShapes.innerTile,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = accentColor,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}
