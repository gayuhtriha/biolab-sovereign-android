package id.gayuh.biolab.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.EcosystemMonitoringSnapshot
import id.gayuh.biolab.data.Fmt
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.WhisperBox
import id.gayuh.biolab.ui.theme.toneColor

@Composable
fun MonitoringDashboardTab(
    snapshot: EcosystemMonitoringSnapshot,
    vault: HardwareKeystoreVault,
    preferredModelId: String,
    unhingedFreeMode: Boolean,
    githubRepoSlug: String,
    routingFeedback: String,
    onProbeNow: () -> Unit,
    onOptimizeModelRouting: () -> Unit,
    onResetTokenCounters: () -> Unit,
    onClearLocalLogs: () -> Unit,
    onOpenGitHubReleases: () -> Unit,
    onOpenApiKeyVault: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val hasPhantomModel = snapshot.frontierModels.any { AiTextCleaner.isPhantomInvalidModel(it.modelId) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

        // 1. DIAGNOSTICS & CONNECTION HEALTH
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Diagnostik Koneksi & Error",
                    color = p.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                UiPill(
                    text = if (snapshot.diagnosticIssues.isEmpty()) "0 Error Aktif ✓" else "${snapshot.diagnosticIssues.size} Atensi",
                    tone = if (snapshot.diagnosticIssues.isEmpty()) SemanticTone.RECOVERY else SemanticTone.CONTEXT
                )
            }
            Spacer(Modifier.height(8.dp))
            if (snapshot.diagnosticIssues.isEmpty()) {
                Text(
                    text = "Seluruh endpoint BioLab (/actions), Open-Meteo Live, Cron Worker, dan Cloud Vault aktif normal.",
                    color = p.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.5.sp
                )
            } else {
                snapshot.diagnosticIssues.forEach { err ->
                    WhisperBox(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Text(err, color = p.amberContext, fontSize = 11.8.sp, lineHeight = 17.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UiPill(text = "Atur Token & Key", selected = true, onClick = onOpenApiKeyVault)
                    UiPill(text = "Tes Ulang", onClick = onProbeNow)
                }
            }
        }

        // 2. LATENCY TELEMETRY
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Telemetri AI & Infrastruktur",
                        color = p.textPrimary,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Dicek ${snapshot.lastProbeWib} · ${snapshot.cloudflare.edgeColo}",
                        color = p.textMuted,
                        fontSize = 11.5.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UiPill(text = "Vault", onClick = onOpenApiKeyVault)
                    UiPill(
                        text = if (snapshot.isProbing) "Memindai..." else "Segarkan",
                        selected = true,
                        onClick = onProbeNow
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MinimalMetricBox(
                    label = "Kecepatan",
                    value = if (snapshot.liveStreamTokensPerSec > 0) "${Fmt.dec1(snapshot.liveStreamTokensPerSec)} tok/d" else "Siaga",
                    sub = if (snapshot.lastTurnTtfbMs > 0) "TTFB ${snapshot.lastTurnTtfbMs} ms" else "Siap",
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricBox(
                    label = "Supabase SG",
                    value = if (snapshot.supabase.rttMs > 0) "${snapshot.supabase.rttMs} ms" else "—",
                    sub = if (snapshot.supabase.reachable) "ap-southeast-1" else "Periksa",
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricBox(
                    label = "Cloudflare WSS",
                    value = if (snapshot.cloudflare.wssConnected) "${snapshot.cloudflare.wssRttMs} ms" else "Direct Aktif",
                    sub = if (snapshot.cloudflare.wssConnected) "Full-Duplex" else "Fast-Lane",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. ACTIVE AI MODELS (Clean Stacked Layout — Zero Text Collision!) + PHANTOM MODEL OPTIMIZER
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Model AI & Routing", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                UiPill(
                    text = if (unhingedFreeMode) "Mode Bebas ✓" else "Fokus Data",
                    tone = if (unhingedFreeMode) SemanticTone.RECOVERY else SemanticTone.SPORT
                )
            }

            Spacer(Modifier.height(12.dp))

            CleanModelRow(
                role = "Model Pilihan Utama",
                friendlyName = AiTextCleaner.friendlyModelName(preferredModelId),
                rawId = preferredModelId,
                desc = if (vault.getLocalProviderKey(AiTextCleaner.providerOfModel(preferredModelId)).isNotEmpty()) {
                    "Jalur Direct Fast-Lane aktif (<350 ms · bebas fallback Llama)"
                } else {
                    "Jalur Cloud Vault 3-Cortex"
                }
            )
            Spacer(Modifier.height(8.dp))
            CleanModelRow(
                role = "Lead Streamer Cloud",
                friendlyName = AiTextCleaner.friendlyModelName(snapshot.activeRoster.leadModel),
                rawId = snapshot.activeRoster.leadModel,
                desc = "Penalaran & percakapan terbuka"
            )
            Spacer(Modifier.height(8.dp))
            CleanModelRow(
                role = "Critic & Verifier",
                friendlyName = AiTextCleaner.friendlyModelName(snapshot.activeRoster.criticModel),
                rawId = snapshot.activeRoster.criticModel,
                desc = "Verifikasi latar belakang"
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasPhantomModel) "Terdeteksi ID lama di katalog Supabase" else "Katalog Model Cloud",
                    color = if (hasPhantomModel) p.amberContext else p.textMuted,
                    fontSize = 11.3.sp,
                    modifier = Modifier.weight(1f)
                )
                UiPill(
                    text = "Optimalkan Prioritas Model",
                    selected = hasPhantomModel,
                    onClick = onOptimizeModelRouting
                )
            }
            if (routingFeedback.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(routingFeedback, color = p.indigoSport, fontSize = 11.2.sp, lineHeight = 16.sp)
            }

            if (snapshot.frontierModels.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                snapshot.frontierModels
                    .filter { !AiTextCleaner.isPhantomInvalidModel(it.modelId) }
                    .forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${AiTextCleaner.friendlyModelName(m.modelId)} (${m.provider})",
                                color = p.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "ELO ${m.personalElo}",
                                color = p.textMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
            }
        }

        // 4. HONEST TOKEN & REAL API COST ACCOUNTING (Replaces Bogus 32.000 / 32.000 Bars!)
        GlassCard(padding = PaddingValues(18.dp)) {
            val sessionTotal = snapshot.sessionPromptTokens + snapshot.sessionCompletionTokens
            val cumulativeTotal = snapshot.total24hPromptTokens + snapshot.total24hCompletionTokens

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Akuntansi Token & Estimasi Biaya", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (cumulativeTotal > 0) {
                        UiPill(text = "Reset", onClick = onResetTokenCounters)
                    }
                    UiPill(text = "Key", onClick = onOpenApiKeyVault)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MinimalMetricBox(
                    label = "Sesi Ini",
                    value = "${Fmt.intId(sessionTotal)} tok",
                    sub = "${AiTextCleaner.formatCostIdrAndUsd(snapshot.sessionCostUsd)} · In ${Fmt.intId(snapshot.sessionPromptTokens)} / Out ${Fmt.intId(snapshot.sessionCompletionTokens)}",
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricBox(
                    label = "Total Tercatat",
                    value = "${Fmt.intId(cumulativeTotal)} tok",
                    sub = AiTextCleaner.formatCostIdrAndUsd(snapshot.cumulativeCostUsd),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Clean Honest Provider Status List (No fake 32.000 / 32.000 bars, hides unused openrouter_fallback!)
            val coreProviders = listOf(
                Triple("gemini", "Google Gemini", "$0,30 / $2,50 per 1M tok (Flash)"),
                Triple("claude", "Anthropic Claude", "$3,00 / $15,00 per 1M tok (Sonnet 4)"),
                Triple("openai", "OpenAI Platform", "$0,40 / $1,60 per 1M tok (4.1 Mini)")
            )
            coreProviders.forEach { (provKey, title, rateNote) ->
                val cloudRow = snapshot.providerQuotas.find { it.provider.equals(provKey, ignoreCase = true) }
                val inCloud = cloudRow?.hasEncryptedKey == true
                val inLocal = vault.getLocalProviderKey(provKey).isNotEmpty()
                val usedTok = vault.getProviderTotalTokens(provKey)

                WhisperBox(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    padding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = p.textPrimary, fontSize = 12.8.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Pemakaian aplikasi: ${Fmt.intId(usedTok)} tok · Tarif $rateNote",
                                color = p.textMuted,
                                fontSize = 10.8.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val badgeLbl = when {
                            inLocal && inCloud -> "Direct + Cloud ✓"
                            inCloud -> "Cloud Vault ✓"
                            inLocal -> "Direct Aktif ✓"
                            else -> "Belum Diisi"
                        }
                        UiPill(
                            text = badgeLbl,
                            tone = if (inCloud || inLocal) SemanticTone.RECOVERY else SemanticTone.CONTEXT
                        )
                    }
                }
            }

            val freeFallbackTok = vault.getProviderTotalTokens("cloudflare_free")
            if (freeFallbackTok > 0) {
                Text(
                    text = "Catatan: ${Fmt.intId(freeFallbackTok)} tok dijawab oleh Workers AI Fallback (Rp 0 / tidak memotong saldo API key berbayarmu). Tempel key favoritmu sekali di Setelan aplikasi untuk mengaktifkan Direct Fast-Lane bebas fallback.",
                    color = p.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // 5. SUPABASE & CLOUDFLARE INFRASTRUCTURE
        GlassCard(padding = PaddingValues(18.dp)) {
            val sb = snapshot.supabase
            val cf = snapshot.cloudflare
            Text("Supabase & Cloudflare Edge", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))

            CleanInfraRow(
                title = "BioLab Pages (/api/health & /actions)",
                sub = "Manifest R2: ${if (cf.r2ManifestPresent) "${cf.r2ManifestBytes} B tersedia" else "Menunggu cek"}",
                badge = if (cf.biolabRttMs > 0) "${cf.biolabRttMs} ms" else "Cek",
                ok = cf.biolabPagesReachable
            )
            Spacer(Modifier.height(8.dp))
            CleanInfraRow(
                title = "Precision Cron Worker (4x WIB)",
                sub = "Berikutnya ${cf.nextCronScheduleWib} (${cf.nextCronCountdownText})",
                badge = if (cf.cronRttMs > 0) "${cf.cronRttMs} ms" else "Cek",
                ok = cf.cronWorkerReachable && cf.cronDispatchReady
            )
            Spacer(Modifier.height(8.dp))
            CleanInfraRow(
                title = "Supabase Postgres (ap-southeast-1)",
                sub = "${sb.projectRef} · Vault ${if (sb.vaultUnlocked) "Terbuka (${sb.providersEncryptedCount} key)" else "Siaga"}",
                badge = if (sb.rttMs > 0) "${sb.rttMs} ms" else "Cek",
                ok = sb.reachable
            )
        }

        // 6. DEDUPLICATED WIB TURN LOG
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Log Putaran AI (WIB)", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                if (snapshot.turnLedger.isNotEmpty()) {
                    UiPill(text = "Bersihkan", onClick = onClearLocalLogs)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (snapshot.turnLedger.isEmpty()) {
                Text("Belum ada log percakapan pada sesi ini.", color = p.textMuted, fontSize = 11.8.sp)
            } else {
                snapshot.turnLedger.take(8).forEach { entry ->
                    val isErr = entry.status.contains("ERR", true) || entry.status.contains("DEGRADED", true)
                    WhisperBox(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "${entry.timestampWib} · ${AiTextCleaner.friendlyModelName(entry.leadModel)}",
                                color = p.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            val rightBadge = if (entry.totalTokens > 0) {
                                "${Fmt.intId(entry.totalTokens)} tok · ${AiTextCleaner.formatCostIdrAndUsd(entry.costUsd)}"
                            } else entry.status
                            Text(
                                text = rightBadge,
                                color = if (isErr) p.amberContext else p.indigoSport,
                                fontSize = 10.8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        val (cleanSum, _) = AiTextCleaner.stripLoggerAndArtifacts(entry.summary)
                        Text(cleanSum.ifBlank { entry.summary }, color = p.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 7. GITHUB REPO OTA RELEASE
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pembaruan Aplikasi (GitHub)", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("$githubRepoSlug · v1.5.0", color = p.textMuted, fontSize = 11.2.sp, fontFamily = FontFamily.Monospace)
                }
                UiPill(text = "Cek Rilis", selected = true, onClick = onOpenGitHubReleases)
            }
        }
    }
}

@Composable
private fun MinimalMetricBox(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    val p = LocalLiquidPalette.current
    WhisperBox(modifier = modifier, padding = PaddingValues(11.dp)) {
        Text(label, color = p.textMuted, fontSize = 10.5.sp, maxLines = 1)
        Text(value, color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CleanModelRow(role: String, friendlyName: String, rawId: String, desc: String) {
    val p = LocalLiquidPalette.current
    WhisperBox(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
        Text(role, color = p.textMuted, fontSize = 10.8.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(
            text = friendlyName,
            color = p.indigoSport,
            fontSize = 13.2.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$rawId · $desc",
            color = p.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CleanInfraRow(title: String, sub: String, badge: String, ok: Boolean) {
    val p = LocalLiquidPalette.current
    WhisperBox(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = p.textPrimary, fontSize = 12.8.sp, fontWeight = FontWeight.Medium)
                Text(sub, color = p.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            UiPill(text = badge, tone = if (ok) SemanticTone.RECOVERY else SemanticTone.CONTEXT)
        }
    }
}
