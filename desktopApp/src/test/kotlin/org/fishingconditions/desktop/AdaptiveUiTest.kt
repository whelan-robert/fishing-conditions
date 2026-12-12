package org.fishingconditions.desktop

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.di.platformModule
import org.fishingconditions.di.sharedModule
import org.fishingconditions.ui.navigation.AdaptiveFishingApp
import org.fishingconditions.ui.navigation.AdaptiveLayoutPolicy
import org.fishingconditions.ui.navigation.AppDestination
import org.fishingconditions.ui.theme.FishingConditionsTheme
import org.koin.compose.KoinContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(
    ExperimentalCoroutinesApi::class,
    ExperimentalTestApi::class,
    ExperimentalMaterial3AdaptiveApi::class
)
class AdaptiveUiTest {
    private lateinit var tempDirPath: Path
    private var previousDataDirProp: String? = null

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        tempDirPath = Files.createTempDirectory("fishing-adaptive-ui-test-")
        previousDataDirProp = System.getProperty("fishingconditions.dataDir")
        System.setProperty("fishingconditions.dataDir", tempDirPath.toAbsolutePath().toString())
        stopKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        if (previousDataDirProp == null) {
            System.clearProperty("fishingconditions.dataDir")
        } else {
            System.setProperty("fishingconditions.dataDir", previousDataDirProp)
        }
        tempDirPath.toFile().deleteRecursively()
        Dispatchers.resetMain()
    }

    @Test
    fun layoutPolicyAdaptsAcrossCompactMediumAndExpandedWindowSizes() {
        val compactInfo = WindowAdaptiveInfo(WindowSizeClass.compute(390f, 844f), Posture())
        val mediumInfo = WindowAdaptiveInfo(WindowSizeClass.compute(700f, 900f), Posture())
        val expandedInfo = WindowAdaptiveInfo(WindowSizeClass.compute(1280f, 860f), Posture())

        assertTrue(AdaptiveLayoutPolicy.isCompactWidth(compactInfo))
        assertFalse(AdaptiveLayoutPolicy.isCompactWidth(mediumInfo))
        assertFalse(AdaptiveLayoutPolicy.isCompactWidth(expandedInfo))

        assertEquals(
            NavigationSuiteType.NavigationBar,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = compactInfo,
                currentDestination = AppDestination.SPOTS,
                currentPane = ListDetailPaneScaffoldRole.List
            )
        )
        assertEquals(
            NavigationSuiteType.None,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = compactInfo,
                currentDestination = AppDestination.SPOTS,
                currentPane = ListDetailPaneScaffoldRole.Detail
            )
        )
        assertEquals(
            NavigationSuiteType.None,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = compactInfo,
                currentDestination = AppDestination.SPOTS,
                currentPane = ListDetailPaneScaffoldRole.Extra
            )
        )
        assertEquals(
            NavigationSuiteType.NavigationBar,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = compactInfo,
                currentDestination = AppDestination.MAP,
                currentPane = ListDetailPaneScaffoldRole.Detail
            )
        )
        assertEquals(
            NavigationSuiteType.NavigationRail,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = mediumInfo,
                currentDestination = AppDestination.SPOTS,
                currentPane = ListDetailPaneScaffoldRole.Detail
            )
        )
        assertEquals(
            NavigationSuiteType.NavigationRail,
            AdaptiveLayoutPolicy.expectedNavigationSuiteType(
                adaptiveInfo = expandedInfo,
                currentDestination = AppDestination.SPOTS,
                currentPane = ListDetailPaneScaffoldRole.Detail
            )
        )
    }

    @Test
    fun compactWindowRendersSinglePaneAndNavigationBar() = runDesktopComposeUiTest(
        width = 390,
        height = 844
    ) {
        val koinApp = startKoin { modules(platformModule(), sharedModule) }
        runBlocking { koinApp.koin.get<FishingRepository>().ensureSeeded() }
        val vmStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
        val lifecycleOwner = TestLifecycleOwner()

        try {
            setContent {
                KoinContext {
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides vmStoreOwner,
                        LocalLifecycleOwner provides lifecycleOwner
                    ) {
                        FishingConditionsTheme {
                            AdaptiveFishingApp(
                                adaptiveInfo = WindowAdaptiveInfo(
                                    WindowSizeClass.compute(390f, 844f),
                                    Posture()
                                )
                            )
                        }
                    }
                }
            }

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Fishing Conditions").fetchSemanticsNodes().isNotEmpty()
            }

            onNodeWithText("Fishing Conditions").assertIsDisplayed()
            onNodeWithText("Spots").assertIsDisplayed()
            onNodeWithText("Map").assertIsDisplayed()
            onNodeWithText("Discover").assertIsDisplayed()
            onNodeWithText("Settings").assertIsDisplayed()
            assertEquals(0, onAllNodesWithContentDescription("Edit spot").fetchSemanticsNodes().size)

            onNodeWithText("Settings").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Units & Storage").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Units & Storage").assertIsDisplayed()
        } finally {
            vmStoreOwner.viewModelStore.clear()
        }
    }

    @Test
    fun expandedWindowRendersDualPaneListAndDetailSimultaneously() = runDesktopComposeUiTest(
        width = 1280,
        height = 860
    ) {
        val koinApp = startKoin { modules(platformModule(), sharedModule) }
        runBlocking { koinApp.koin.get<FishingRepository>().ensureSeeded() }
        val vmStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
        val lifecycleOwner = TestLifecycleOwner()

        try {
            setContent {
                KoinContext {
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides vmStoreOwner,
                        LocalLifecycleOwner provides lifecycleOwner
                    ) {
                        FishingConditionsTheme {
                            AdaptiveFishingApp(
                                adaptiveInfo = WindowAdaptiveInfo(
                                    WindowSizeClass.compute(1280f, 860f),
                                    Posture()
                                )
                            )
                        }
                    }
                }
            }

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Fishing Conditions").fetchSemanticsNodes().isNotEmpty() &&
                    onAllNodesWithContentDescription("Edit spot").fetchSemanticsNodes().isNotEmpty()
            }

            onNodeWithText("Fishing Conditions").assertIsDisplayed()
            onNodeWithContentDescription("Edit spot").assertIsDisplayed()
            onNodeWithText("Settings").assertIsDisplayed()
        } finally {
            vmStoreOwner.viewModelStore.clear()
        }
    }

    private class TestLifecycleOwner : LifecycleOwner {
        private val testLifecycle = object : Lifecycle() {
            override val currentState: State get() = State.RESUMED

            override fun addObserver(observer: LifecycleObserver) {
                when (observer) {
                    is DefaultLifecycleObserver -> {
                        observer.onCreate(this@TestLifecycleOwner)
                        observer.onStart(this@TestLifecycleOwner)
                        observer.onResume(this@TestLifecycleOwner)
                    }
                    is LifecycleEventObserver -> {
                        observer.onStateChanged(this@TestLifecycleOwner, Event.ON_CREATE)
                        observer.onStateChanged(this@TestLifecycleOwner, Event.ON_START)
                        observer.onStateChanged(this@TestLifecycleOwner, Event.ON_RESUME)
                    }
                }
            }

            override fun removeObserver(observer: LifecycleObserver) = Unit
        }

        override val lifecycle: Lifecycle get() = testLifecycle
    }
}
