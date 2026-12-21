package com.valence.app.ui.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.valence.app.MainActivity
import com.valence.app.ValenceApplication
import com.valence.app.data.notifications.NudgeNotificationHelper
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.theme.QuadrantColors
import com.valence.app.ui.theme.ValenceDarkColorScheme
import java.time.LocalDate

class ValenceQuickLogWidget : GlanceAppWidget() {

    companion object {
        private val TILE_1X1_SIZE = DpSize(40.dp, 40.dp)
        private val COMPACT_SIZE = DpSize(110.dp, 40.dp)
        private val WIDE_SIZE = DpSize(180.dp, 40.dp)
    }

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(TILE_1X1_SIZE, COMPACT_SIZE, WIDE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as? ValenceApplication)?.container?.checkInRepository
        val latest = repo?.getLatestSnapshot()
        val todayIso = LocalDate.now().toString()
        val todayCount = repo?.countForDate(todayIso) ?: 0

        val currentPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        if (currentPrefs[ValenceQuickLogWidgetState.KEY_LAST_EMOTION] != latest?.emotionName ||
            currentPrefs[ValenceQuickLogWidgetState.KEY_LAST_QUADRANT] != latest?.quadrant?.name ||
            currentPrefs[ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS] != latest?.epochMillis ||
            currentPrefs[ValenceQuickLogWidgetState.KEY_TODAY_DATE] != todayIso ||
            currentPrefs[ValenceQuickLogWidgetState.KEY_TODAY_COUNT] != todayCount
        ) {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[ValenceQuickLogWidgetState.KEY_TODAY_DATE] = todayIso
                    this[ValenceQuickLogWidgetState.KEY_TODAY_COUNT] = todayCount
                    if (latest != null) {
                        this[ValenceQuickLogWidgetState.KEY_LAST_EMOTION] = latest.emotionName
                        this[ValenceQuickLogWidgetState.KEY_LAST_QUADRANT] = latest.quadrant.name
                        this[ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS] = latest.epochMillis
                    } else {
                        remove(ValenceQuickLogWidgetState.KEY_LAST_EMOTION)
                        remove(ValenceQuickLogWidgetState.KEY_LAST_QUADRANT)
                        remove(ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS)
                    }
                }
            }
        }

        provideContent {
            ValenceGlanceTheme {
                val prefs = currentState<Preferences>()
                val lastEmotion = prefs[ValenceQuickLogWidgetState.KEY_LAST_EMOTION]
                val lastQuadrant = prefs[ValenceQuickLogWidgetState.KEY_LAST_QUADRANT]
                    ?.let { raw -> runCatching { Quadrant.valueOf(raw) }.getOrNull() }
                val lastEpochMillis = prefs[ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS]
                val currentTodayIso = LocalDate.now().toString()
                val resolvedTodayCount = ValenceQuickLogWidgetState.resolveTodayCount(
                    storedDate = prefs[ValenceQuickLogWidgetState.KEY_TODAY_DATE],
                    storedCount = prefs[ValenceQuickLogWidgetState.KEY_TODAY_COUNT],
                    todayIso = currentTodayIso
                )
                val relativeTime = ValenceQuickLogWidgetState.formatRelativeTime(
                    lastEpochMillis = lastEpochMillis,
                    nowEpochMillis = System.currentTimeMillis()
                )

                val width = LocalSize.current.width
                when {
                    width >= WIDE_SIZE.width -> WideQuickLogContent(
                        context = context,
                        lastEmotion = lastEmotion,
                        lastQuadrant = lastQuadrant,
                        relativeTime = relativeTime,
                        todayCount = resolvedTodayCount
                    )
                    width >= COMPACT_SIZE.width -> CompactQuickLogContent(
                        context = context,
                        lastEmotion = lastEmotion,
                        lastQuadrant = lastQuadrant,
                        relativeTime = relativeTime
                    )
                    else -> Tile1x1QuickLogContent(
                        context = context,
                        todayCount = resolvedTodayCount,
                        lastQuadrant = lastQuadrant
                    )
                }
            }
        }
    }

    @Composable
    private fun ValenceGlanceTheme(content: @Composable () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            GlanceTheme(content = content)
        } else {
            GlanceTheme(
                colors = ColorProviders(
                    light = ValenceDarkColorScheme,
                    dark = ValenceDarkColorScheme
                ),
                content = content
            )
        }
    }

    @Composable
    private fun Tile1x1QuickLogContent(
        context: Context,
        todayCount: Int,
        lastQuadrant: Quadrant?
    ) {
        val openLogIntent = createLaunchIntent(context, quadrant = null)
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(20.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .clickable(actionStartActivity(openLogIntent))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ValenceQuickLogWidgetState.formatCompactBadge(todayCount),
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (lastQuadrant != null && todayCount > 0) {
                        val dotColor = QuadrantColors.palette(lastQuadrant).primary
                        Box(
                            modifier = GlanceModifier
                                .size(6.dp)
                                .cornerRadius(3.dp)
                                .background(ColorProvider(day = dotColor, night = dotColor))
                        ) {}
                        Spacer(modifier = GlanceModifier.width(4.dp))
                    }
                    Text(
                        text = "Log",
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }

    @Composable
    private fun CompactQuickLogContent(
        context: Context,
        lastEmotion: String?,
        lastQuadrant: Quadrant?,
        relativeTime: String
    ) {
        val openLogIntent = createLaunchIntent(context, quadrant = null)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(20.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(openLogIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotColor = lastQuadrant?.let { QuadrantColors.palette(it).primary }
                    ?: Color(0xFF6E6E6E)
                Box(
                    modifier = GlanceModifier
                        .size(8.dp)
                        .cornerRadius(4.dp)
                        .background(ColorProvider(day = dotColor, night = dotColor))
                ) {}
                Spacer(modifier = GlanceModifier.width(5.dp))
                Text(
                    text = if (lastEmotion != null) "$lastEmotion · $relativeTime" else "Log mood",
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuadrantTapButton(
                    context = context,
                    quadrant = Quadrant.HIGH_UNPLEASANT,
                    label = "Hi−",
                    modifier = GlanceModifier.defaultWeight().height(26.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                QuadrantTapButton(
                    context = context,
                    quadrant = Quadrant.HIGH_PLEASANT,
                    label = "Hi+",
                    modifier = GlanceModifier.defaultWeight().height(26.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                QuadrantTapButton(
                    context = context,
                    quadrant = Quadrant.LOW_UNPLEASANT,
                    label = "Lo−",
                    modifier = GlanceModifier.defaultWeight().height(26.dp)
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                QuadrantTapButton(
                    context = context,
                    quadrant = Quadrant.LOW_PLEASANT,
                    label = "Lo+",
                    modifier = GlanceModifier.defaultWeight().height(26.dp)
                )
            }
        }
    }

    @Composable
    private fun WideQuickLogContent(
        context: Context,
        lastEmotion: String?,
        lastQuadrant: Quadrant?,
        relativeTime: String,
        todayCount: Int
    ) {
        val openLogIntent = createLaunchIntent(context, quadrant = null)
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(20.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .clickable(actionStartActivity(openLogIntent))
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dotColor = lastQuadrant?.let { QuadrantColors.palette(it).primary }
                        ?: Color(0xFF6E6E6E)
                    Box(
                        modifier = GlanceModifier
                            .size(9.dp)
                            .cornerRadius(5.dp)
                            .background(ColorProvider(day = dotColor, night = dotColor))
                    ) {}
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = lastEmotion ?: "Valence",
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(2.dp))
                val subtitle = if (lastEmotion != null) {
                    val countSuffix = if (todayCount > 0) " · $todayCount today" else ""
                    "$relativeTime$countSuffix"
                } else {
                    "Tap a quadrant to log"
                }
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 11.sp
                    )
                )
            }

            Column(
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuadrantTapButton(
                        context = context,
                        quadrant = Quadrant.HIGH_UNPLEASANT,
                        label = "Hi−",
                        modifier = GlanceModifier.width(42.dp).height(26.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    QuadrantTapButton(
                        context = context,
                        quadrant = Quadrant.HIGH_PLEASANT,
                        label = "Hi+",
                        modifier = GlanceModifier.width(42.dp).height(26.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuadrantTapButton(
                        context = context,
                        quadrant = Quadrant.LOW_UNPLEASANT,
                        label = "Lo−",
                        modifier = GlanceModifier.width(42.dp).height(26.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    QuadrantTapButton(
                        context = context,
                        quadrant = Quadrant.LOW_PLEASANT,
                        label = "Lo+",
                        modifier = GlanceModifier.width(42.dp).height(26.dp)
                    )
                }
            }
        }
    }

    @Composable
    private fun QuadrantTapButton(
        context: Context,
        quadrant: Quadrant,
        label: String,
        modifier: GlanceModifier
    ) {
        val palette = QuadrantColors.palette(quadrant)
        val intent = createLaunchIntent(context, quadrant = quadrant)
        Box(
            modifier = modifier
                .cornerRadius(9.dp)
                .background(ColorProvider(day = palette.primary, night = palette.primary))
                .clickable(actionStartActivity(intent)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(day = palette.onTile, night = palette.onTile),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }

    private fun createLaunchIntent(context: Context, quadrant: Quadrant?): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            // Unique URI per quadrant prevents Android from collapsing PendingIntents.
            data = Uri.parse(
                if (quadrant != null) "valence://quick-log/${quadrant.name}" else "valence://quick-log/home"
            )
            putExtra(NudgeNotificationHelper.EXTRA_OPEN_LOG_HOME, true)
            if (quadrant != null) {
                putExtra(MainActivity.EXTRA_PRESELECT_QUADRANT, quadrant.name)
            }
        }
    }
}
