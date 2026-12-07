package id.gayuh.biolab.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.EcosystemMonitoringSnapshot
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.liquidBounceClick
import id.gayuh.biolab.ui.theme.toneColor
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dedicated Sovereign Monitoring Tab (`Monitor`):
 * 1. Live 3-Cortex AI Model Roster (`Lead`, `Critic`, `Scout`, `Edge Fallback`, `Embedding`) with exact model IDs, ELO & S_eff
 * 2. Real-Time Token Telemetry (`Prompt Tokens`, `Completion Tokens`, `Total Session & 24h Tokens`, `tok/s` streaming throughput)
 *    + Per-Provider Supabase `provider_vault` Token Headroom Bars (`remaining_tokens / tpm_limit`)
 * 3. Per-Turn AI Model & Token Audit Ledger (`system_audit_ledger` + Live WSS session turns)
 * 4. Supabase (`ap-southeast-1` · `nwuuyaknehmncknhxhih.supabase.co`) Live RTT, Anti-Pause Heartbeat, & Table/Vector Health
 * 5. Cloudflare Edge (`tricore-nexus.pages.dev` WSS + KV, `gayuh-biolab.pages.dev` + R2 Vault, `tricore-nexus-cron` 4x/day WIB countdown)
 * 6. Dedicated GitHub Repository (`gayuhtriha/biolab-sovereign-android`) OTA Release & Improvement Hub
 */
@Composable
fun MonitoringDashboardTab(
    snapshot: EcosystemMonitoringSnapshot,
    githubRepoSlug: String,
    onProbeNow: () -> Unit,
    onOpenGitHubReleases: () -> Unit,
    onOpenVaultSettings: () -> Unit
) {
    val p = LocalLiquidPalette.current
    var pulsePhase by remember { mutableFloatStateOf(0f) }

    // 120fps Zero-Recomposition Telemetry Pulse Oscilloscope
    LaunchedEffect(Unit) {
        var t0 = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (t0 == 0L) t0 = nanos
                pulsePhase = (nanos - t0) / 1_000_000_000f
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {

        // 1. HERO LIVE TELEMETRY OSCILLOSCOPE + PROBE TRIGGER
        GlassCard(accentTone = SemanticTone.SPORT, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CortexPrismIcon(tint = p.skySleep, size = 24.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Pusat Telemetri 3-Cortex & Cloud",
                            color = p.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pembaruan ${snapshot.lastProbeWib} · ${snapshot.cloudflare.edgeColo}",
                            color = p.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                UiPill(
                    text = if (snapshot.isProbing) "Memindai..." else "Probe Live",
                    tone = SemanticTone.RECOVERY,
                    selected = true,
                    onClick = onProbeNow
                )
            }

            Spacer(Modifier.height(10.dp))

            // 120fps Live Neural/Edge Heartbeat Wave Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.bgSecondary.copy(alpha = 0.72f))
            ) {
                val t = pulsePhase
                val w = size.width
                val midY = size.height * 0.5f
                val wave = Path().apply {
                    moveTo(0f, midY)
                    var x = 0f
                    while (x <= w) {
                        val normX = x / w
                        val envelope = sin(normX * Math.PI).toFloat()
                        val y = midY +
                            (sin(x * 0.045f - t * 5.2f) * 8f + sin(x * 0.11f - t * 8.4f) * 3.5f) * envelope
                        lineTo(x, y)
                        x += 6f
                    }
                }
                drawPath(
                    path = wave,
                    brush = Brush.horizontalGradient(
                        listOf(p.skySleep, p.indigoSport, p.emeraldRecovery)
                    ),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryKpiChip(
                    label = "Throughput Stream",
                    value = "${"%.1f".format(snapshot.liveStreamTokensPerSec)} tok/d",
                    sub = "TTFB ${snapshot.lastTurnTtfbMs} ms",
                    tone = SemanticTone.SPORT,
                    modifier = Modifier.weight(1f)
                )
                TelemetryKpiChip(
                    label = "Supabase SG",
                    value = "${snapshot.supabase.rttMs} ms",
                    sub = if (snapshot.supabase.reachable) "ONLINE · RLS" else "OFFLINE",
                    tone = if (snapshot.supabase.reachable) SemanticTone.RECOVERY else SemanticTone.ALERT,
                    modifier = Modifier.weight(1f)
                )
                TelemetryKpiChip(
                    label = "Cloudflare WSS",
                    value = "${snapshot.cloudflare.wssRttMs} ms",
                    sub = if (snapshot.cloudflare.wssConnected) "WSS LIVE" else "HTTP READY",
                    tone = if (snapshot.cloudflare.wssConnected) SemanticTone.RECOVERY else SemanticTone.SLEEP,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. ACTIVE 3-CORTEX AI MODELS ROSTER + FRONTIER ELO TABLE
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CortexPrismIcon(tint = p.indigoSport, size = 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Model AI 3-Cortex Aktif",
                        color = p.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                UiPill(text = snapshot.activeRoster.protocol, tone = SemanticTone.SPORT)
            }

            Spacer(Modifier.height(10.dp))

            ModelRoleRow(
                roleBadge = "Cortex-1 Lead",
                modelName = snapshot.activeRoster.leadModel,
                desc = "Penalaran klinis utama & streaming token real-time",
                tone = SemanticTone.SPORT
            )
            Spacer(Modifier.height(7.dp))
            ModelRoleRow(
                roleBadge = "Cortex-2 Critic",
                modelName = snapshot.activeRoster.criticModel,
                desc = "Audit angka faktual Garmin & sintesis kartu visual",
                tone = SemanticTone.RECOVERY
            )
            Spacer(Modifier.height(7.dp))
            ModelRoleRow(
                roleBadge = "Cortex-3 Scout",
                modelName = snapshot.activeRoster.scoutModel,
                desc = "Jalur cepat suara live Bahasa Indonesia (<250 ms)",
                tone = SemanticTone.SLEEP
            )
            Spacer(Modifier.height(7.dp))
            ModelRoleRow(
                roleBadge = "Edge & Vektor",
                modelName = "${snapshot.activeRoster.fallbackEdgeModel} · ${snapshot.activeRoster.embeddingModel}",
                desc = "Fallback Workers AI & memori HNSW 1024-dimensi",
                tone = SemanticTone.CONTEXT
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Peringkat Frontier Models (Supabase frontier_models)",
                color = p.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))

            snapshot.frontierModels.forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = m.modelId,
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${m.provider.uppercase()} · ${m.tier} · ELO ${m.personalElo}",
                            color = p.textMuted,
                            fontSize = 10.5.sp
                        )
                    }
                    UiPill(
                        text = "S_eff ${"%.1f".format(m.sEff)}",
                        tone = if (m.isActive) SemanticTone.RECOVERY else SemanticTone.CONTEXT
                    )
                }
            }
        }

        // 3. REAL-TIME TOKEN COUNTERS & PROVIDER VAULT TPM QUOTAS
        GlassCard(accentTone = SemanticTone.SLEEP, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TokenFluxIcon(tint = p.skySleep, size = 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Pemakaian & Kuota Token AI",
                        color = p.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                UiPill(text = "AES-256-GCM Vault", tone = SemanticTone.SLEEP, onClick = onOpenVaultSettings)
            }

            Spacer(Modifier.height(10.dp))

            val sessionTotal = snapshot.sessionPromptTokens + snapshot.sessionCompletionTokens
            val dayTotal = snapshot.total24hPromptTokens + snapshot.total24hCompletionTokens

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryKpiChip(
                    label = "Token Sesi Aktif",
                    value = "%,d".format(sessionTotal).replace(',', '.'),
                    sub = "In ${snapshot.sessionPromptTokens} · Out ${snapshot.sessionCompletionTokens}",
                    tone = SemanticTone.SLEEP,
                    modifier = Modifier.weight(1f)
                )
                TelemetryKpiChip(
                    label = "Akumulasi 24 Jam",
                    value = "%,d".format(dayTotal).replace(',', '.'),
                    sub = "In %,d · Out %,d".format(snapshot.total24hPromptTokens, snapshot.total24hCompletionTokens).replace(',', '.'),
                    tone = SemanticTone.SPORT,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Sisa Kuota Token per Menit (TPM) — provider_vault",
                color = p.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            snapshot.providerQuotas.forEach { q ->
                val ratio = (q.remainingTokens.toFloat() / max(1, q.tpmLimit).toFloat()).coerceIn(0f, 1f)
                val animRatio by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
                    label = "providerQuotaBar"
                )
                val barTone = when {
                    !q.active || q.cooldownUntil != null -> SemanticTone.ALERT
                    ratio > 0.35f -> SemanticTone.RECOVERY
                    else -> SemanticTone.CONTEXT
                }

                Column(modifier = Modifier.padding(bottom = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${q.provider.uppercase()} · ${q.tier}",
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "%,d / %,d tok".format(q.remainingTokens, q.tpmLimit).replace(',', '.'),
                            color = p.toneColor(barTone),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(p.borderSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animRatio)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(p.toneColor(barTone))
                        )
                    }
                }
            }
        }

        // 4. SUPABASE (ap-southeast-1) LIVE INFRASTRUCTURE MONITOR
        GlassCard(accentTone = SemanticTone.RECOVERY, padding = PaddingValues(15.dp)) {
            val sb = snapshot.supabase
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SupabaseMatrixIcon(tint = p.emeraldRecovery, size = 21.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Supabase Nexus Monitor",
                            color = p.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${sb.projectRef}.supabase.co · ${sb.region}",
                            color = p.textMuted,
                            fontSize = 10.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                UiPill(
                    text = if (sb.reachable) "ONLINE · ${sb.rttMs} ms" else "PERIKSA",
                    tone = if (sb.reachable) SemanticTone.RECOVERY else SemanticTone.ALERT
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryKpiChip(
                    label = "Core DNA & RLS",
                    value = "DNA v${sb.dnaVersion}",
                    sub = "10 Tabel RLS Aktif",
                    tone = SemanticTone.RECOVERY,
                    modifier = Modifier.weight(1f)
                )
                TelemetryKpiChip(
                    label = "HNSW Vector",
                    value = "${sb.hnswVectorDim}-dim",
                    sub = "${sb.entitiesCount} Entitas · ${sb.habitsCount} Habit",
                    tone = SemanticTone.SLEEP,
                    modifier = Modifier.weight(1f)
                )
                TelemetryKpiChip(
                    label = "Anti-Pause",
                    value = if (sb.antiPauseHeartbeat) "AKTIF" else "IDLE",
                    sub = "${sb.providersEncryptedCount} Key Terenkripsi",
                    tone = SemanticTone.SPORT,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. CLOUDFLARE EDGE ECOSYSTEM MONITOR (PAGES + WSS + KV + R2 + PRECISION CRON 4x/DAY)
        GlassCard(accentTone = SemanticTone.CONTEXT, padding = PaddingValues(15.dp)) {
            val cf = snapshot.cloudflare
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CloudflareWaveIcon(tint = p.amberContext, size = 21.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Cloudflare Edge & Cron Monitor",
                            color = p.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pages · WSS · KV · R2 Vault · Precision Cron Worker",
                            color = p.textMuted,
                            fontSize = 10.8.sp
                        )
                    }
                }
                UiPill(text = cf.edgeColo, tone = SemanticTone.CONTEXT)
            }

            Spacer(Modifier.height(10.dp))

            CloudServiceStatusRow(
                name = "Tri-Core Nexus Edge & KV",
                detail = "tricore-nexus.pages.dev · BIOLAB_STATE (${cf.kvLastMetricDate})",
                badge = "${cf.nexusRttMs} ms",
                ok = cf.nexusPagesReachable
            )
            Spacer(Modifier.height(7.dp))
            CloudServiceStatusRow(
                name = "Gayuh BioLab Pages & R2 Vault",
                detail = "${cf.r2VaultBucket} · manifest ${(cf.r2ManifestBytes / 1024)} KB · Sync #${cf.latestSyncId}",
                badge = "${cf.biolabRttMs} ms",
                ok = cf.biolabPagesReachable && cf.r2ManifestPresent
            )
            Spacer(Modifier.height(7.dp))
            CloudServiceStatusRow(
                name = "Precision Cron Worker (4x WIB)",
                detail = "${cf.cronWorkerName} · Berikutnya ${cf.nextCronScheduleWib} (${cf.nextCronCountdownText})",
                badge = if (cf.cronDispatchReady) "READY · ${cf.cronRttMs} ms" else "CEK TOKEN",
                ok = cf.cronWorkerReachable && cf.cronDispatchReady
            )

            Spacer(Modifier.height(10.dp))

            // 4x Daily WIB Cron Schedule Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cf.cronSchedulesWib.forEach { slot ->
                    val isNext = slot == cf.nextCronScheduleWib
                    UiPill(
                        text = slot,
                        tone = if (isNext) SemanticTone.CONTEXT else SemanticTone.SLEEP,
                        selected = isNext,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6. PER-TURN AI MODEL & TOKEN AUDIT LEDGER
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat Putaran Model & Token",
                    color = p.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                UiPill(text = "${snapshot.turnLedger.size} Jejak Terakhir", tone = SemanticTone.SPORT)
            }

            Spacer(Modifier.height(10.dp))

            snapshot.turnLedger.take(8).forEach { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(p.bgSecondary.copy(alpha = 0.68f))
                        .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
                        .padding(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entry.timestampWib} · ${entry.traceId}",
                            color = p.textMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        UiPill(
                            text = if (entry.totalTokens > 0) "${entry.totalTokens} tok · ${entry.latencyMs} ms" else "${entry.status} · ${entry.latencyMs} ms",
                            tone = if (entry.verified) SemanticTone.RECOVERY else SemanticTone.CONTEXT
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Lead: ${entry.leadModel}  |  Critic: ${entry.criticModel}",
                        color = p.skySleep,
                        fontSize = 11.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.totalTokens > 0) {
                        Text(
                            text = "Prompt ${entry.promptTokens} tok + Output ${entry.completionTokens} tok (${entry.tokensPerSec} tok/d)",
                            color = p.textSecondary,
                            fontSize = 10.8.sp
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = entry.summary,
                        color = p.textPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 7. DEDICATED GITHUB REPOSITORY & CONTINUOUS IMPROVEMENT OTA HUB
        GlassCard(accentTone = SemanticTone.SPORT, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Repo Khusus & Rilis APK Otomatis",
                        color = p.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "github.com/$githubRepoSlug · v1.2.0-poco-f6 (120Hz)",
                        color = p.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                UiPill(
                    text = "Cek Rilis APK",
                    tone = SemanticTone.SPORT,
                    selected = true,
                    onClick = onOpenGitHubReleases
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = " Setiap peningkatan fitur (improvement) yang di-push ke branch main otomatis dikompilasi GitHub Actions menjadi BioLab-Sovereign-POCO-F6-latest.apk siap unduh.",
                color = p.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun TelemetryKpiChip(
    label: String,
    value: String,
    sub: String,
    tone: SemanticTone,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    val col = p.toneColor(tone)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(p.bgSecondary.copy(alpha = 0.75f))
            .border(1.dp, col.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = p.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = col, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = p.textSecondary, fontSize = 9.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ModelRoleRow(
    roleBadge: String,
    modelName: String,
    desc: String,
    tone: SemanticTone
) {
    val p = LocalLiquidPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(p.bgSecondary.copy(alpha = 0.65f))
            .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UiPill(text = roleBadge, tone = tone)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = modelName,
                    color = p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(text = desc, color = p.textMuted, fontSize = 10.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CloudServiceStatusRow(
    name: String,
    detail: String,
    badge: String,
    ok: Boolean
) {
    val p = LocalLiquidPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(p.bgSecondary.copy(alpha = 0.65f))
            .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(detail, color = p.textMuted, fontSize = 10.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        UiPill(text = badge, tone = if (ok) SemanticTone.RECOVERY else SemanticTone.ALERT)
    }
}
