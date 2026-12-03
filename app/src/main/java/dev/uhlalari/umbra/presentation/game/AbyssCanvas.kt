package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.domain.AbyssRules
import dev.uhlalari.umbra.domain.AbyssWorld
import dev.uhlalari.umbra.domain.BurstKind
import dev.uhlalari.umbra.domain.Enemy
import dev.uhlalari.umbra.domain.EnemyKind
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Projectile
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AbyssCanvas(state: GameState, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val world = state.world ?: return@Canvas
        val unit = state.viewport?.unit ?: return@Canvas
        val scope = NeonScope(this, unit, 1.dp.toPx(), textMeasurer)
        val lantern = state.hover ?: state.pen
        lantern?.let { scope.lanternGlow(it, world.uvActive) }
        scope.core(world, state.shieldAngle)
        world.filaments.forEach { filament ->
            val fade = 1f - (world.elapsedMs - filament.bornAtMs).toFloat() / AbyssRules.FILAMENT_LIFETIME_MS
            scope.filament(filament.segment.start, filament.segment.end, fade.coerceIn(0f, 1f))
        }
        world.enemies.forEach { enemy ->
            scope.enemy(enemy, revealed = AbyssRules.isRevealed(world, enemy.position, lantern, enemy.kind.phantom))
        }
        world.projectiles.forEach(scope::projectile)
        world.bursts.forEach { burst ->
            val lifetime = AbyssRules.burstLifetimeMs(burst.kind)
            val progress = ((world.elapsedMs - burst.bornAtMs).toFloat() / lifetime).coerceIn(0f, 1f)
            scope.burst(burst.center, burst.kind, burst.seed, progress, burst.value)
        }
        state.pen?.takeIf { state.phase != Phase.OVER }?.let { scope.energyRing(it, world.energy) }
    }
}

private class NeonScope(val draw: DrawScope, val unit: Float, val dp: Float, val text: TextMeasurer) {

    fun px(point: Point) = Offset(point.x * unit, point.y * unit)

    fun lanternGlow(center: Point, uv: Boolean) {
        val radius = AbyssRules.LANTERN_RADIUS * unit
        val color = if (uv) UmbraColors.UvGlow else UmbraColors.Lantern
        draw.drawCircle(
            brush = Brush.radialGradient(listOf(color, Color.Transparent), px(center), radius),
            radius = radius,
            center = px(center),
        )
    }

    fun core(world: AbyssWorld, shieldAngle: Float?) {
        val center = px(world.core.center)
        val glow = AbyssRules.CORE_GLOW_RADIUS * unit
        val radius = world.core.radius * unit
        val integrity = world.core.integrity
        draw.drawCircle(
            brush = Brush.radialGradient(listOf(UmbraColors.CoreGlow, Color.Transparent), center, glow),
            radius = glow,
            center = center,
        )
        draw.drawCircle(UmbraColors.White.copy(alpha = 0.85f), radius * (0.5f + 0.3f * integrity), center)
        draw.drawCircle(UmbraColors.Cyan.copy(alpha = 0.25f), radius * 1.3f, center, style = Stroke(6 * dp))
        val ringColor = lerpColor(UmbraColors.Magenta, UmbraColors.Cyan, integrity)
        draw.drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * integrity,
            useCenter = false,
            topLeft = center - Offset(radius * 1.3f, radius * 1.3f),
            size = Size(radius * 2.6f, radius * 2.6f),
            style = Stroke(2.5f * dp, cap = StrokeCap.Round),
        )
        shieldAngle?.let { shield(center, it) }
    }

    private fun shield(center: Offset, angle: Float) {
        val radius = AbyssRules.SHIELD_RADIUS * unit
        val start = Math.toDegrees((angle - AbyssRules.SHIELD_HALF_SPAN).toDouble()).toFloat()
        val sweep = Math.toDegrees((2 * AbyssRules.SHIELD_HALF_SPAN).toDouble()).toFloat()
        listOf(10f to 0.15f, 5f to 0.35f, 2f to 1f).forEach { (width, alpha) ->
            draw.drawArc(
                color = UmbraColors.Cyan.copy(alpha = alpha),
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width * dp, cap = StrokeCap.Round),
            )
        }
    }

    fun filament(start: Point, end: Point, fade: Float) {
        val a = px(start)
        val b = px(end)
        draw.drawLine(UmbraColors.Filament.copy(alpha = 0.16f * fade), a, b, 14 * dp, StrokeCap.Round)
        draw.drawLine(UmbraColors.Filament.copy(alpha = 0.35f * fade), a, b, 6 * dp, StrokeCap.Round)
        draw.drawLine(UmbraColors.White.copy(alpha = fade), a, b, 1.8f * dp, StrokeCap.Round)
    }

    fun enemy(enemy: Enemy, revealed: Boolean) {
        val radius = enemy.kind.radius
        val center = enemy.position
        if (enemy.kind.phantom && !revealed) return
        val alpha = if (revealed) 1f else FAINT
        when (enemy.kind) {
            EnemyKind.PHANTOM -> {
                val wisp = EnemyShapes.wisp(center, radius, enemy.heading)
                neon(wisp, UmbraColors.Phantom, alpha, glow = true)
                draw.drawCircle(UmbraColors.White.copy(alpha = 0.8f), radius * 0.25f * unit, px(center))
            }
            EnemyKind.CRAWLER -> {
                val outline = EnemyShapes.triangle(center, radius, enemy.heading)
                neon(outline, UmbraColors.CrawlerViolet, alpha, revealed)
                if (revealed) {
                    val inner = EnemyShapes.triangle(center, radius * 0.45f, enemy.heading)
                    draw.drawPath(path(inner), UmbraColors.CrawlerCore.copy(alpha = 0.9f))
                }
            }
            EnemyKind.ARMORED -> {
                neon(EnemyShapes.hexagon(center, radius), UmbraColors.ArmoredCyan, alpha, revealed)
                if (revealed) {
                    neon(EnemyShapes.hexagon(center, radius * 0.8f), UmbraColors.ArmoredCyan, 0.5f, glow = false)
                    draw.drawCircle(UmbraColors.ArmoredRing, radius * 0.5f * unit, px(center), style = Stroke(3 * dp))
                    draw.drawCircle(UmbraColors.ArmoredCyan.copy(alpha = 0.7f), radius * 0.36f * unit, px(center), style = Stroke(1.2f * dp))
                }
            }
            EnemyKind.SHOOTER -> {
                val star = EnemyShapes.star(center, radius, radius * 0.28f, enemy.heading)
                neon(star, UmbraColors.ShooterBlue, alpha, revealed)
                if (revealed) {
                    (0 until 4).forEach { index ->
                        val angle = enemy.heading + (index * 2 + 1) * (Math.PI / 4).toFloat()
                        val tip = EnemyShapes.polar(center, radius * 0.6f, angle)
                        draw.drawLine(UmbraColors.ShooterOrange, px(center), px(tip), 1.5f * dp, StrokeCap.Round)
                    }
                    val heart = EnemyShapes.regular(center, radius * 0.22f, 4, enemy.heading)
                    draw.drawPath(path(heart), UmbraColors.Projectile)
                }
            }
            EnemyKind.CRYSTAL -> {
                val gem = EnemyShapes.crystal(center, radius)
                neon(gem, UmbraColors.CrystalLime, alpha, revealed)
                if (revealed) {
                    val strength = enemy.health.toFloat() / enemy.kind.health
                    gem.forEach { vertex ->
                        draw.drawLine(UmbraColors.CrystalLime.copy(alpha = 0.5f), px(center), px(vertex), 1f * dp)
                    }
                    draw.drawCircle(
                        brush = Brush.radialGradient(
                            listOf(UmbraColors.CrystalHeart.copy(alpha = 0.4f + 0.6f * strength), Color.Transparent),
                            px(center),
                            radius * unit * 0.7f,
                        ),
                        radius = radius * unit * 0.7f,
                        center = px(center),
                    )
                }
            }
        }
        if (revealed && enemy.shieldedMs > 0L) {
            draw.drawCircle(UmbraColors.White.copy(alpha = 0.35f), radius * unit * 1.2f, px(center), style = Stroke(2 * dp))
        }
    }

    fun projectile(projectile: Projectile) {
        val heading = atan2(projectile.velocity.y, projectile.velocity.x)
        val size = AbyssRules.PROJECTILE_RADIUS
        val diamond = listOf(
            EnemyShapes.polar(projectile.position, size * 1.8f, heading),
            EnemyShapes.polar(projectile.position, size * 0.6f, heading + (Math.PI / 2).toFloat()),
            EnemyShapes.polar(projectile.position, size * 1.4f, heading + Math.PI.toFloat()),
            EnemyShapes.polar(projectile.position, size * 0.6f, heading - (Math.PI / 2).toFloat()),
        )
        val color = if (projectile.reflected) UmbraColors.ShooterOrange else UmbraColors.ShooterBlue
        neon(diamond, color, 1f, glow = true)
        draw.drawPath(path(diamond), UmbraColors.Projectile)
    }

    fun burst(center: Point, kind: BurstKind, seed: Int, progress: Float, value: Int) {
        if (kind == BurstKind.PORTAL) return portal(center, progress)
        if (kind == BurstKind.CAGE && value > 0) comboLabel(center, value, progress)
        val (color, reach) = when (kind) {
            BurstKind.PORTAL -> UmbraColors.CrawlerViolet to 0f
            BurstKind.CUT -> UmbraColors.CrawlerCore to 0.08f
            BurstKind.CAGE -> UmbraColors.CrystalLime to 0.2f
            BurstKind.OVERLOAD -> UmbraColors.Filament to 0.1f
            BurstKind.CORE -> UmbraColors.Magenta to 0.07f
        }
        val alpha = 1f - progress
        val origin = px(center)
        EnemyShapes.burstRays(seed).forEach { (angle, length) ->
            val outer = reach * unit * length * (0.3f + 0.7f * progress)
            val inner = outer * 0.45f * progress
            val dx = cos(angle)
            val dy = sin(angle)
            draw.drawLine(
                color.copy(alpha = alpha),
                origin + Offset(dx * inner, dy * inner),
                origin + Offset(dx * outer, dy * outer),
                1.6f * dp,
                StrokeCap.Round,
            )
        }
    }

    private fun portal(center: Point, progress: Float) {
        val origin = px(center)
        val alpha = 1f - progress
        val radius = (0.04f + 0.08f * progress) * unit
        draw.drawCircle(
            brush = Brush.radialGradient(listOf(UmbraColors.CrawlerViolet.copy(alpha = 0.5f * alpha), Color.Transparent), origin, radius * 1.6f),
            radius = radius * 1.6f,
            center = origin,
        )
        draw.drawCircle(UmbraColors.CrawlerViolet.copy(alpha = alpha), radius, origin, style = Stroke(2 * dp))
        draw.drawCircle(UmbraColors.ArmoredCyan.copy(alpha = alpha * 0.7f), radius * 0.6f, origin, style = Stroke(1.2f * dp))
    }

    private fun comboLabel(center: Point, kills: Int, progress: Float) {
        val layout = text.measure(
            "+$kills",
            TextStyle(color = UmbraColors.CrystalLime, fontSize = 28.sp, fontWeight = FontWeight.Bold),
        )
        val origin = px(center) - Offset(layout.size.width / 2f, layout.size.height / 2f + progress * 40 * dp)
        draw.drawText(layout, topLeft = origin, alpha = 1f - progress)
    }

    fun energyRing(center: Point, energy: Float) {
        val radius = 22 * dp
        val origin = px(center)
        val color = if (energy < AbyssRules.OVERLOAD_COST) UmbraColors.Amber else UmbraColors.Cyan
        draw.drawCircle(color.copy(alpha = 0.18f), radius, origin, style = Stroke(3 * dp))
        draw.drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * energy.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = origin - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(3 * dp, cap = StrokeCap.Round),
        )
    }

    private fun neon(points: List<Point>, color: Color, alpha: Float, glow: Boolean) {
        val outline = path(points)
        if (glow) {
            draw.drawPath(outline, color.copy(alpha = 0.12f * alpha), style = Stroke(9 * dp, join = StrokeJoin.Round))
            draw.drawPath(outline, color.copy(alpha = 0.3f * alpha), style = Stroke(4.5f * dp, join = StrokeJoin.Round))
        }
        draw.drawPath(outline, color.copy(alpha = alpha), style = Stroke(1.8f * dp, join = StrokeJoin.Round))
    }

    private fun path(points: List<Point>) = Path().apply {
        points.forEachIndexed { index, point ->
            val offset = px(point)
            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
        }
        close()
    }

    private fun lerpColor(from: Color, to: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        return Color(
            red = from.red + (to.red - from.red) * t,
            green = from.green + (to.green - from.green) * t,
            blue = from.blue + (to.blue - from.blue) * t,
            alpha = 1f,
        )
    }

    private companion object {
        const val FAINT = 0.2f
    }
}
