package com.salihkartal.hamle.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.DaySessionGroup
import com.salihkartal.hamle.data.DaySummary
import com.salihkartal.hamle.data.DayTimelineSlice
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.data.StudyTag
import com.salihkartal.hamle.ui.components.ProgressiveBlurEdge
import com.salihkartal.hamle.ui.components.ProgressiveBlurEdgeVeil
import com.salihkartal.hamle.ui.components.progressiveBlurSource
import com.salihkartal.hamle.ui.components.rememberProgressiveBlurSource
import com.salihkartal.hamle.ui.theme.JetBrainsMono
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DayScreen(
  state: HamleState,
  selectedDate: LocalDate,
  nowMs: Long,
  onBack: () -> Unit,
  onSelectDate: (LocalDate) -> Unit,
  onUpdateSegment: (String, ClockSide, String?, Long, Long) -> Unit,
  onDeleteSegment: (String) -> Unit,
  onDeleteSession: (String) -> Unit,
  onAddManualSegment: (ClockSide, String?, Long, Long) -> Unit,
) {
  val colors = LocalHamleColors.current
  val zoneId = ZoneId.systemDefault()
  // Minute-bucketed analytics: DayScreen displays minute precision, so avoid recomputing 7 days at 1 Hz
  val minuteBucketMs = (nowMs / 60_000L) * 60_000L
  val today = remember(minuteBucketMs) { Instant.ofEpochMilli(minuteBucketMs).atZone(zoneId).toLocalDate() }
  val summary = remember(state, selectedDate, minuteBucketMs) {
    HamleAnalytics.summarizeDay(state, selectedDate, nowMs, zoneId)
  }
  val weekSummaries = remember(state, today, minuteBucketMs) {
    HamleAnalytics.summarizeLast7Days(state, today, nowMs, zoneId)
  }
  val tagMap = remember(state.tags) { state.tags.associateBy { it.id } }

  var editingSlice by remember { mutableStateOf<DayTimelineSlice?>(null) }
  var deletingSession by remember { mutableStateOf<DaySessionGroup?>(null) }
  var expandedSessionIds by remember(selectedDate) { mutableStateOf(setOf<String>()) }
  var showAddManual by remember { mutableStateOf(false) }

  val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr-TR")) }
  val listState = rememberLazyListState()
  val blurSource = rememberProgressiveBlurSource()

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val headerHeight = 60.dp

  val topBlurTarget by remember {
    derivedStateOf {
      if (listState.firstVisibleItemIndex > 0) 1f
      else (listState.firstVisibleItemScrollOffset / 48f).coerceIn(0f, 1f)
    }
  }
  val bottomBlurTarget by remember {
    derivedStateOf { if (listState.canScrollForward) 1f else 0f }
  }
  val topBlurStrength by animateFloatAsState(topBlurTarget, tween(180), label = "dayTopBlur")
  val bottomBlurStrength by animateFloatAsState(bottomBlurTarget, tween(220), label = "dayBottomBlur")

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .progressiveBlurSource(blurSource),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = statusBarTop + headerHeight + 10.dp,
        bottom = navBarBottom + 24.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Hero Split Summary Card
      item {
        DaySummaryHeroCard(
          summary = summary,
          dailyGoalMinutes = state.settings.dailyGoalMinutes,
        )
      }

      // 24-hour timeline strip
      item {
        DayTimelineCard(
          summary = summary,
          tagMap = tagMap,
        )
      }

      // Tag distribution card
      if (summary.tagBreakdowns.isNotEmpty()) {
        item {
          TagBreakdownCard(summary = summary)
        }
      }

      // Last 7 days bar chart
      item {
        WeeklyChartCard(
          week = weekSummaries,
          selectedDate = selectedDate,
          dailyGoalMinutes = state.settings.dailyGoalMinutes,
          onSelectDate = onSelectDate,
        )
      }

      // Session history header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "OTURUMLAR (${summary.sessions.size})",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
          Text(
            text = "Detay ve düzenleme için dokun",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
        }
      }

      if (summary.sessions.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "Bu gün henüz kayıt yok",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
              )
              Text(
                text = "Saat ekranında Odak’a dokunduğunda oturumların burada görünecek.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
              )
            }
          }
        }
      } else {
        items(summary.sessions.reversed(), key = { "${it.sessionId}-${it.startMs}" }) { session ->
          val isExpanded = session.sessionId in expandedSessionIds
          SessionGroupCard(
            session = session,
            tagMap = tagMap,
            isExpanded = isExpanded,
            onCardClick = {
              if (session.slices.size == 1) {
                val onlySlice = session.slices.first()
                if (!onlySlice.isLive) {
                  editingSlice = onlySlice
                }
              } else {
                expandedSessionIds = if (isExpanded) {
                  expandedSessionIds - session.sessionId
                } else {
                  expandedSessionIds + session.sessionId
                }
              }
            },
            onEditSlice = { slice ->
              if (!slice.isLive) {
                editingSlice = slice
              }
            },
            onRequestDeleteSession = {
              if (!session.isLive) {
                deletingSession = session
              }
            },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    // Top progressive blur veil behind floating header
    ProgressiveBlurEdgeVeil(
      sourceLayer = blurSource,
      edge = ProgressiveBlurEdge.TOP,
      surfaceColor = colors.canvas,
      height = statusBarTop + headerHeight + 24.dp,
      strength = topBlurStrength,
      modifier = Modifier.align(Alignment.TopCenter),
    )

    // Floating date navigation header
    Row(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .statusBarsPadding()
        .height(headerHeight)
        .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = colors.inkPrimary)
        }
        IconButton(onClick = { onSelectDate(selectedDate.minusDays(1)) }) {
          Icon(Icons.Rounded.ChevronLeft, contentDescription = "Önceki gün", tint = colors.inkPrimary)
        }
        Column(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = selectedDate != today) { onSelectDate(today) }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = if (selectedDate == today) "Bugün" else selectedDate.format(dateFormatter),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp),
            color = colors.inkPrimary,
          )
          if (selectedDate == today) {
            Text(
              text = selectedDate.format(dateFormatter),
              style = MaterialTheme.typography.bodyMedium,
              color = colors.inkSecondary,
            )
          }
        }
        IconButton(
          onClick = { if (selectedDate.isBefore(today)) onSelectDate(selectedDate.plusDays(1)) },
          enabled = selectedDate.isBefore(today),
        ) {
          Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = "Sonraki gün",
            tint = if (selectedDate.isBefore(today)) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.4f),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceElevated.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .clickable { showAddManual = true },
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Text("Ekle", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
        }
      }
    }

    // Bottom progressive blur edge softener above system gesture bar
    ProgressiveBlurEdgeVeil(
      sourceLayer = blurSource,
      edge = ProgressiveBlurEdge.BOTTOM,
      surfaceColor = colors.canvas,
      height = navBarBottom + 36.dp,
      strength = bottomBlurStrength,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }

  editingSlice?.let { slice ->
    SegmentEditorDialog(
      title = "Bloğu Düzenle",
      date = selectedDate,
      initialSide = slice.side,
      initialTagId = slice.tagId,
      initialStartMs = slice.startMs,
      initialEndMs = slice.endMs,
      tags = state.tags,
      onDismiss = { editingSlice = null },
      onSave = { side, tagId, startMs, endMs ->
        onUpdateSegment(slice.segmentId, side, tagId, startMs, endMs)
        editingSlice = null
      },
      onDelete = {
        onDeleteSegment(slice.segmentId)
        editingSlice = null
      },
    )
  }

  deletingSession?.let { targetSession ->
    AlertDialog(
      onDismissRequest = { deletingSession = null },
      containerColor = colors.surfaceElevated,
      title = {
        Text("Oturumu sil?", color = colors.inkPrimary)
      },
      text = {
        Text(
          text = "${HamleAnalytics.formatClockTime(targetSession.startMs)} – ${HamleAnalytics.formatClockTime(targetSession.endMs)} arasındaki oturum ve içindeki ${targetSession.slices.size} blok silinecek.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkSecondary,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteSession(targetSession.sessionId)
            expandedSessionIds = expandedSessionIds - targetSession.sessionId
            deletingSession = null
          },
        ) {
          Text("Sil", color = colors.overtime, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingSession = null }) {
          Text("İptal", color = colors.inkSecondary)
        }
      },
    )
  }

  if (showAddManual) {
    val defaultEnd = selectedDate.atTime(LocalTime.now().withSecond(0).withNano(0))
      .atZone(zoneId).toInstant().toEpochMilli()
    val defaultStart = defaultEnd - 30 * 60_000L
    SegmentEditorDialog(
      title = "Manuel Kayıt Ekle",
      date = selectedDate,
      initialSide = ClockSide.FOCUS,
      initialTagId = state.selectedTagId,
      initialStartMs = defaultStart,
      initialEndMs = defaultEnd,
      tags = state.tags,
      onDismiss = { showAddManual = false },
      onSave = { side, tagId, startMs, endMs ->
        onAddManualSegment(side, tagId, startMs, endMs)
        showAddManual = false
      },
      onDelete = null,
    )
  }
}

@Composable
private fun DaySummaryHeroCard(
  summary: DaySummary,
  dailyGoalMinutes: Int,
) {
  val colors = LocalHamleColors.current
  val goalMs = dailyGoalMinutes.coerceAtLeast(30) * 60_000L
  val goalPct = ((summary.focusMs.toFloat() / goalMs.toFloat()) * 100f).roundToInt().coerceAtMost(999)
  val focusPct = (summary.focusRatio * 100f).roundToInt()

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("ODAK", style = MaterialTheme.typography.labelSmall, color = colors.pair.focusActive)
          Text(
            text = HamleAnalytics.formatHumanDuration(summary.focusMs),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp, fontFamily = JetBrainsMono),
            color = colors.inkPrimary,
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text("MOLA", style = MaterialTheme.typography.labelSmall, color = colors.pair.breakActive)
          Text(
            text = HamleAnalytics.formatHumanDuration(summary.breakMs),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp, fontFamily = JetBrainsMono),
            color = colors.inkSecondary,
          )
        }
      }

      // Focus vs Break split ratio bar
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(10.dp)
          .clip(RoundedCornerShape(5.dp))
          .background(colors.surface),
      ) {
        if (summary.totalMs > 0L) {
          Row(modifier = Modifier.fillMaxSize()) {
            if (summary.focusMs > 0L) {
              Box(
                modifier = Modifier
                  .fillMaxHeight()
                  .weight(summary.focusMs.toFloat())
                  .background(colors.pair.focusActive),
              )
            }
            if (summary.breakMs > 0L) {
              Box(
                modifier = Modifier
                  .fillMaxHeight()
                  .weight(summary.breakMs.toFloat())
                  .background(colors.pair.breakActive),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (summary.totalMs > 0L) "Odak oranı %$focusPct" else "Odak / mola dengesi",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkSecondary,
        )
        Text(
          text = "Hedef: %$goalPct (${HamleAnalytics.formatHumanDuration(goalMs)})",
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
          color = colors.pair.focusActive,
        )
      }
    }
  }
}

@Composable
private fun DayTimelineCard(
  summary: DaySummary,
  tagMap: Map<String, StudyTag>,
) {
  val colors = LocalHamleColors.current

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "24 SAATLİK ŞERİT",
          style = MaterialTheme.typography.labelSmall,
          color = colors.inkMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LegendDot(label = "Odak", color = colors.pair.focusActive)
          LegendDot(label = "Mola", color = colors.pair.breakActive)
        }
      }

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(42.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.surface),
      ) {
        val totalMinutes = 1440f
        // Subtle 6-hour guide ticks
        listOf(360f, 720f, 1080f).forEach { minute ->
          val x = (minute / totalMinutes) * size.width
          drawLine(
            color = colors.border,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1.dp.toPx(),
          )
        }

        summary.slices.forEach { slice ->
          val left = (slice.startMinuteOfDay / totalMinutes).coerceIn(0f, 1f) * size.width
          val right = (slice.endMinuteOfDay / totalMinutes).coerceIn(0f, 1f) * size.width
          val width = (right - left).coerceAtLeast(3.dp.toPx())
          val blockColor = if (slice.side == ClockSide.FOCUS) {
            slice.tagId?.let { tagMap[it]?.let { t -> Color(t.colorHex) } } ?: colors.pair.focusActive
          } else {
            colors.pair.breakActive
          }
          drawRoundRect(
            color = blockColor,
            topLeft = Offset(left, 4.dp.toPx()),
            size = Size(width, size.height - 8.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { label ->
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMono,
              fontSize = 10.sp,
            ),
            color = colors.inkMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun LegendDot(label: String, color: Color) {
  val colors = LocalHamleColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color),
    )
    Text(label, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
  }
}

@Composable
private fun TagBreakdownCard(summary: DaySummary) {
  val colors = LocalHamleColors.current
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "DERS / ETİKET DAĞILIMI",
        style = MaterialTheme.typography.labelSmall,
        color = colors.inkMuted,
      )
      summary.tagBreakdowns.forEach { item ->
        val pct = (item.fraction * 100f).roundToInt()
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(Color(item.tag.colorHex)),
              )
              Text(item.tag.name, style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
            }
            Text(
              text = "${HamleAnalytics.formatHumanDuration(item.durationMs)} · %$pct",
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontSize = 12.sp),
              color = colors.inkSecondary,
            )
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(colors.surface),
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(item.fraction.coerceIn(0.02f, 1f))
                .background(Color(item.tag.colorHex)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WeeklyChartCard(
  week: List<DaySummary>,
  selectedDate: LocalDate,
  dailyGoalMinutes: Int,
  onSelectDate: (LocalDate) -> Unit,
) {
  val colors = LocalHamleColors.current
  val goalMs = dailyGoalMinutes.coerceAtLeast(30) * 60_000L
  val maxMs = maxOf(goalMs, week.maxOfOrNull { it.totalMs } ?: 0L, 60 * 60_000L)
  val dayFmt = remember { DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("tr-TR")) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "SON 7 GÜN",
          style = MaterialTheme.typography.labelSmall,
          color = colors.inkMuted,
        )
        val weekFocus = week.sumOf { it.focusMs }
        Text(
          text = "Toplam ${HamleAnalytics.formatHumanDuration(weekFocus)}",
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontSize = 12.sp),
          color = colors.inkSecondary,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(110.dp),
      ) {
        // Goal dashed reference line
        Canvas(modifier = Modifier.fillMaxSize()) {
          val goalY = size.height * (1f - (goalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f))
          drawLine(
            color = colors.border,
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
          )
        }

        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.Bottom,
        ) {
          week.forEach { day ->
            val isSelected = day.date == selectedDate
            val focusFrac = (day.focusMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
            val breakFrac = (day.breakMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f - focusFrac)

            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSelectDate(day.date) }
                .padding(horizontal = 4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Bottom,
            ) {
              Box(
                modifier = Modifier
                  .width(20.dp)
                  .weight(1f),
                contentAlignment = Alignment.BottomCenter,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.Bottom,
                ) {
                  if (breakFrac > 0.01f) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height((96f * breakFrac).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(colors.pair.breakActive.copy(alpha = if (isSelected) 0.9f else 0.55f)),
                    )
                  }
                  if (focusFrac > 0.01f) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height((96f * focusFrac).dp.coerceAtLeast(4.dp))
                        .clip(
                          if (breakFrac > 0.01f) RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)
                          else RoundedCornerShape(4.dp),
                        )
                        .background(colors.pair.focusActive.copy(alpha = if (isSelected) 1f else 0.65f)),
                    )
                  }
                  if (focusFrac <= 0.01f && breakFrac <= 0.01f) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.surface),
                    )
                  }
                }
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        week.forEach { day ->
          val isSelected = day.date == selectedDate
          Text(
            text = day.date.format(dayFmt).take(3),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) colors.pair.focusActive else colors.inkMuted,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun SessionGroupCard(
  session: DaySessionGroup,
  tagMap: Map<String, StudyTag>,
  isExpanded: Boolean,
  onCardClick: () -> Unit,
  onEditSlice: (DayTimelineSlice) -> Unit,
  onRequestDeleteSession: () -> Unit,
) {
  val colors = LocalHamleColors.current
  val primaryTag = session.primaryTagId?.let { tagMap[it] }
  val accentColor = when {
    session.focusMs > 0L -> primaryTag?.let { Color(it.colorHex) } ?: colors.pair.focusActive
    else -> colors.pair.breakActive
  }

  val tagNames = remember(session.tagIds, tagMap) {
    session.tagIds.mapNotNull { tagMap[it]?.name }
  }
  val title = when {
    tagNames.size == 1 -> tagNames.first()
    tagNames.size == 2 -> "${tagNames[0]} · ${tagNames[1]}"
    tagNames.size > 2 -> "${tagNames[0]}, ${tagNames[1]} +${tagNames.size - 2}"
    session.focusMs > 0L -> "Odak Oturumu"
    else -> "Mola Oturumu"
  }

  val breakdownLabel = buildString {
    if (session.focusMs > 0L) {
      append("Odak ${HamleAnalytics.formatHumanDuration(session.focusMs)}")
    }
    if (session.breakMs > 0L) {
      if (isNotEmpty()) append(" · ")
      append("Mola ${HamleAnalytics.formatHumanDuration(session.breakMs)}")
    }
    if (session.focusMs > 0L && session.breakMs > 0L) {
      append(" · %${(session.focusRatio * 100f).roundToInt()}")
    }
  }

  val isMultiSlice = session.slices.size > 1
  val canClickCard = isMultiSlice || !session.isLive

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(enabled = canClickCard, onClick = onCardClick)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .width(4.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = title,
                  style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                  color = colors.inkPrimary,
                )
                if (session.isLive) {
                  Text("· CANLI", style = MaterialTheme.typography.labelSmall, color = accentColor)
                }
              }
              Text(
                text = "${HamleAnalytics.formatClockTime(session.startMs)} – ${HamleAnalytics.formatClockTime(session.endMs)}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono, fontSize = 12.sp),
                color = colors.inkSecondary,
              )
              if (breakdownLabel.isNotEmpty()) {
                Text(
                  text = breakdownLabel,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = colors.inkMuted,
                )
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = HamleAnalytics.formatHumanDuration(session.totalMs),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontSize = 15.sp),
                color = colors.inkPrimary,
              )
              if (isMultiSlice) {
                Text(
                  text = "${session.slices.size} parça",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  color = colors.inkMuted,
                )
              }
            }
            if (isMultiSlice) {
              Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) "Daralt" else "Detayı aç",
                tint = colors.inkMuted,
                modifier = Modifier.size(20.dp),
              )
            } else if (!session.isLive) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Düzenle",
                tint = colors.inkMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        // Mini chronological composition bar for multi-part sessions
        if (isMultiSlice && session.totalMs > 0L) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(5.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(colors.surface),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            session.slices.forEach { slice ->
              if (slice.durationMs > 0L) {
                val sliceColor = if (slice.side == ClockSide.FOCUS) {
                  slice.tagId?.let { tagMap[it]?.let { t -> Color(t.colorHex) } } ?: colors.pair.focusActive
                } else {
                  colors.pair.breakActive
                }
                val weight = (slice.durationMs.toFloat() / session.totalMs.toFloat()).coerceAtLeast(0.03f)
                Box(
                  modifier = Modifier
                    .fillMaxHeight()
                    .weight(weight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(sliceColor),
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = isMultiSlice && isExpanded,
        enter = expandVertically(tween(180)) + fadeIn(tween(160)),
        exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(color = colors.border, thickness = 1.dp)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(colors.surface.copy(alpha = 0.55f))
              .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            session.slices.forEach { slice ->
              val sliceTag = slice.tagId?.let { tagMap[it] }
              val sliceColor = if (slice.side == ClockSide.FOCUS) {
                sliceTag?.let { Color(it.colorHex) } ?: colors.pair.focusActive
              } else {
                colors.pair.breakActive
              }
              val sliceLabel = if (slice.side == ClockSide.FOCUS) {
                sliceTag?.name ?: "Odak"
              } else {
                "Mola"
              }

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !slice.isLive) { onEditSlice(slice) }
                  .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(sliceColor),
                  )
                  Text(
                    text = sliceLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = colors.inkPrimary,
                  )
                  Text(
                    text = "${HamleAnalytics.formatClockTime(slice.startMs)}–${HamleAnalytics.formatClockTime(slice.endMs)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono, fontSize = 11.sp),
                    color = colors.inkMuted,
                  )
                  if (slice.isLive) {
                    Text("· CANLI", style = MaterialTheme.typography.labelSmall, color = sliceColor)
                  }
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = HamleAnalytics.formatHumanDuration(slice.durationMs),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontSize = 12.sp),
                    color = colors.inkSecondary,
                  )
                  if (!slice.isLive) {
                    Icon(
                      imageVector = Icons.Rounded.Edit,
                      contentDescription = "Düzenle",
                      tint = colors.inkMuted,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }

            if (!session.isLive) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(
                  onClick = onRequestDeleteSession,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = colors.overtime,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Oturumu Sil",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = colors.overtime,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SegmentEditorDialog(
  title: String,
  date: LocalDate,
  initialSide: ClockSide,
  initialTagId: String?,
  initialStartMs: Long,
  initialEndMs: Long,
  tags: List<StudyTag>,
  onDismiss: () -> Unit,
  onSave: (ClockSide, String?, Long, Long) -> Unit,
  onDelete: (() -> Unit)?,
) {
  val colors = LocalHamleColors.current
  val zoneId = ZoneId.systemDefault()
  val startTime = remember(initialStartMs) { Instant.ofEpochMilli(initialStartMs).atZone(zoneId).toLocalTime() }
  val endTime = remember(initialEndMs) { Instant.ofEpochMilli(initialEndMs).atZone(zoneId).toLocalTime() }

  var side by remember { mutableStateOf(initialSide) }
  var selectedTagId by remember { mutableStateOf(initialTagId ?: tags.firstOrNull()?.id) }
  var startText by remember { mutableStateOf(String.format(Locale.US, "%02d:%02d", startTime.hour, startTime.minute)) }
  var endText by remember { mutableStateOf(String.format(Locale.US, "%02d:%02d", endTime.hour, endTime.minute)) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surfaceElevated,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, color = colors.inkPrimary)
        if (onDelete != null) {
          IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = colors.overtime)
          }
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Side toggle
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ClockSide.entries.forEach { option ->
            val selected = side == option
            val activeColor = if (option == ClockSide.FOCUS) colors.pair.focusActive else colors.pair.breakActive
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (selected) activeColor else colors.surface,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { side = option },
            ) {
              Box(
                modifier = Modifier.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (option == ClockSide.FOCUS) "Odak" else "Mola",
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) Color.White else colors.inkPrimary,
                )
              }
            }
          }
        }

        // Time inputs HH:mm
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startText,
            onValueChange = { startText = it; errorMsg = null },
            label = { Text("Başlangıç (SS:DD)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endText,
            onValueChange = { endText = it; errorMsg = null },
            label = { Text("Bitiş (SS:DD)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        if (side == ClockSide.FOCUS) {
          Text("Etiket", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            tags.forEach { tag ->
              val selected = selectedTagId == tag.id
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) Color(tag.colorHex) else colors.surface,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { selectedTagId = tag.id },
              ) {
                Text(
                  text = tag.name,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) Color.White else colors.inkPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
          }
        }

        errorMsg?.let {
          Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.overtime)
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val parsedStart = parseHourMinute(startText)
          val parsedEnd = parseHourMinute(endText)
          if (parsedStart == null || parsedEnd == null) {
            errorMsg = "Saat formatı SS:DD olmalı (örn. 14:30)."
            return@TextButton
          }
          val sMs = date.atTime(parsedStart).atZone(zoneId).toInstant().toEpochMilli()
          val eMs = date.atTime(parsedEnd).atZone(zoneId).toInstant().toEpochMilli()
          if (eMs <= sMs) {
            errorMsg = "Bitiş saati başlangıçtan sonra olmalı."
            return@TextButton
          }
          onSave(side, if (side == ClockSide.FOCUS) selectedTagId else null, sMs, eMs)
        },
      ) {
        Text("Kaydet", color = colors.pair.focusActive, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("İptal", color = colors.inkSecondary)
      }
    },
  )
}

private fun parseHourMinute(raw: String): LocalTime? {
  val parts = raw.trim().split(":")
  if (parts.size != 2) return null
  val h = parts[0].toIntOrNull() ?: return null
  val m = parts[1].toIntOrNull() ?: return null
  if (h !in 0..23 || m !in 0..59) return null
  return LocalTime.of(h, m)
}
