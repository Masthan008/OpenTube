package io.github.aedev.flow.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry
import io.github.aedev.flow.data.local.PageTransitionStyle
import io.github.aedev.flow.ui.components.layout.navigation.FlowTab
import io.github.aedev.flow.ui.theme.NavigationMotion

/** How the screen changes between two back stack entries. */
internal enum class NavTransitionKind {
    /** A route that leaves on its first frame is involved: nothing moves. */
    NONE,

    /** Between two tabs' first screens: a fade-through, since neither is deeper than the other. */
    TAB,

    /** Into or out of a page: it slides in from the edge. */
    PAGE,
}

private val INSTANT_ROUTES =
    setOf(
        MUSIC_PLAYER_ROUTE_PATTERN,
        LINKED_PLAYLIST_ROUTE_PATTERN,
        PLAYER_ROUTE_PATTERN,
        ON_REPEAT_SHUFFLE_ROUTE,
        WIDGET_PLAYLIST_ROUTE,
    )

/** Search counts as a tab only when the bar has a Search tab; otherwise it is a page over the tab it was opened from. */
internal fun navTransitionKind(
    fromRoute: String?,
    fromTab: FlowTab?,
    toRoute: String?,
    toTab: FlowTab?,
    searchIsTab: Boolean,
): NavTransitionKind {
    if (fromRoute in INSTANT_ROUTES || toRoute in INSTANT_ROUTES) return NavTransitionKind.NONE
    val searchInvolved = fromTab == FlowTab.Search || toTab == FlowTab.Search
    val twoTabs = fromTab != null && toTab != null && fromTab != toTab
    return if (twoTabs && (!searchInvolved || searchIsTab)) NavTransitionKind.TAB else NavTransitionKind.PAGE
}

/**
 * The NavHost's transitions. A page slides in over the page it came from, which drifts a quarter
 * of the way out underneath, or follows OpenAnimation's chosen [pageTransitionStyle].
 * With [reducedMotion] (a low-RAM phone, battery saver) tabs swap at once and pages slide briskly.
 */
internal class FlowNavTransitions(
    private val searchIsTab: () -> Boolean,
    private val reducedMotion: () -> Boolean = { false },
    private val pageTransitionStyle: () -> PageTransitionStyle = { PageTransitionStyle.SLIDE },
) {
    private fun pageSlide() = if (reducedMotion()) NavigationMotion.PageSlideBrisk else NavigationMotion.PageSlide

    private var tabTapTargetId: String? = null

    /**
     * Called right after a tab tap navigates, with the entry it landed on. A tab can reopen on a
     * page deeper in its saved stack, and that switch still fades through like any other.
     */
    fun markTabTap(entryId: String?) {
        tabTapTargetId = entryId
    }

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.kind(): NavTransitionKind {
        val tapTarget = tabTapTargetId
        if (tapTarget != targetState.id) tabTapTargetId = null
        val kind =
            navTransitionKind(
                fromRoute = initialState.destination.route,
                fromTab = initialState.flowTab(),
                toRoute = targetState.destination.route,
                toTab = targetState.flowTab(),
                searchIsTab = searchIsTab(),
            )
        val tabSwitch = kind == NavTransitionKind.TAB || (kind == NavTransitionKind.PAGE && tapTarget == targetState.id)
        return when {
            tabSwitch && reducedMotion() -> NavTransitionKind.NONE
            tabSwitch -> NavTransitionKind.TAB
            else -> kind
        }
    }

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> {
                EnterTransition.None
            }

            NavTransitionKind.TAB -> {
                fadeIn(NavigationMotion.TabFadeIn)
            }

            NavTransitionKind.PAGE -> {
                when (if (reducedMotion()) PageTransitionStyle.SLIDE else pageTransitionStyle()) {
                    PageTransitionStyle.SLIDE -> {
                        slideIntoContainer(SlideDirection.Start, pageSlide())
                    }

                    PageTransitionStyle.FADE -> {
                        fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
                    }

                    PageTransitionStyle.ZOOM -> {
                        fadeIn(animationSpec = tween(220)) +
                            scaleIn(
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                                initialScale = 0.92f,
                            )
                    }

                    PageTransitionStyle.RISE -> {
                        fadeIn(animationSpec = tween(220)) +
                            slideInVertically(
                                initialOffsetY = { (it * 0.10f).toInt() },
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            )
                    }
                }
            }
        }
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> {
                ExitTransition.None
            }

            NavTransitionKind.TAB -> {
                fadeOut(NavigationMotion.TabFadeOut)
            }

            NavTransitionKind.PAGE -> {
                when (if (reducedMotion()) PageTransitionStyle.SLIDE else pageTransitionStyle()) {
                    PageTransitionStyle.SLIDE -> {
                        slideOutOfContainer(SlideDirection.Start, pageSlide()) { it / UNDERNEATH_SHARE }
                    }

                    PageTransitionStyle.FADE -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing))
                    }

                    PageTransitionStyle.ZOOM -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing)) +
                            scaleOut(animationSpec = tween(220, easing = FastOutSlowInEasing), targetScale = 1.06f)
                    }

                    PageTransitionStyle.RISE -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing)) +
                            slideOutVertically(
                                targetOffsetY = { -(it * 0.05f).toInt() },
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                            )
                    }
                }
            }
        }
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> {
                EnterTransition.None
            }

            NavTransitionKind.TAB -> {
                fadeIn(NavigationMotion.TabFadeIn)
            }

            NavTransitionKind.PAGE -> {
                when (if (reducedMotion()) PageTransitionStyle.SLIDE else pageTransitionStyle()) {
                    PageTransitionStyle.SLIDE -> {
                        slideIntoContainer(SlideDirection.End, pageSlide()) { it / UNDERNEATH_SHARE }
                    }

                    PageTransitionStyle.FADE -> {
                        fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
                    }

                    PageTransitionStyle.ZOOM -> {
                        fadeIn(animationSpec = tween(220)) +
                            scaleIn(animationSpec = tween(240, easing = FastOutSlowInEasing), initialScale = 1.06f)
                    }

                    PageTransitionStyle.RISE -> {
                        fadeIn(animationSpec = tween(220)) +
                            slideInVertically(
                                initialOffsetY = { -(it * 0.05f).toInt() },
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                            )
                    }
                }
            }
        }
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> {
                ExitTransition.None
            }

            NavTransitionKind.TAB -> {
                fadeOut(NavigationMotion.TabFadeOut)
            }

            NavTransitionKind.PAGE -> {
                when (if (reducedMotion()) PageTransitionStyle.SLIDE else pageTransitionStyle()) {
                    PageTransitionStyle.SLIDE -> {
                        slideOutOfContainer(SlideDirection.End, pageSlide())
                    }

                    PageTransitionStyle.FADE -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing))
                    }

                    PageTransitionStyle.ZOOM -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing)) +
                            scaleOut(
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                                targetScale = 0.92f,
                            )
                    }

                    PageTransitionStyle.RISE -> {
                        fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing)) +
                            slideOutVertically(
                                targetOffsetY = { (it * 0.10f).toInt() },
                                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            )
                    }
                }
            }
        }
    }

    // A back gesture seeks these by its progress, so every part shares one linear duration and
    // follows the finger; a spring's open-ended duration let the fades finish a quarter of the way
    // in and left a cancelled gesture's state behind for the next one (#1069).
    val predictivePopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> EnterTransition.None
            NavTransitionKind.TAB -> fadeIn(tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing))
            NavTransitionKind.PAGE -> slideIntoContainer(SlideDirection.End, predictiveBackSpec()) { it / UNDERNEATH_SHARE }
        }
    }

    val predictivePopExit: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> ExitTransition.None
            NavTransitionKind.TAB -> fadeOut(tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing))
            NavTransitionKind.PAGE -> slideOutOfContainer(SlideDirection.End, predictiveBackSpec())
        }
    }

    private fun <T> predictiveBackSpec() = tween<T>(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing)
}

private const val PREDICTIVE_BACK_DURATION_MS = 300
private const val UNDERNEATH_SHARE = 4
