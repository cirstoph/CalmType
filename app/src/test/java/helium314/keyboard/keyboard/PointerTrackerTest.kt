package helium314.keyboard.keyboard

import helium314.keyboard.keyboard.internal.GestureStrokeRecognitionParams
import helium314.keyboard.keyboard.internal.TimerProxy
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PointerTrackerTest {
    private val settingsValuesField = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
    private val listenerField = PointerTracker::class.java.getDeclaredField("sListener").apply { isAccessible = true }
    private val timerProxyField = PointerTracker::class.java.getDeclaredField("sTimerProxy").apply { isAccessible = true }
    private val recognitionParamsField = PointerTracker::class.java.getDeclaredField(
        "sGestureStrokeRecognitionParams",
    ).apply { isAccessible = true }
    private var originalSettingsValues: SettingsValues? = null
    private var originalListener: KeyboardActionListener? = null
    private var originalTimerProxy: TimerProxy? = null
    private var originalRecognitionParams: GestureStrokeRecognitionParams? = null

    @BeforeTest fun setUp() {
        originalSettingsValues = settingsValuesField.get(Settings.getInstance()) as SettingsValues?
        originalListener = listenerField.get(null) as KeyboardActionListener
        originalTimerProxy = timerProxyField.get(null) as TimerProxy?
        originalRecognitionParams = recognitionParamsField.get(null) as GestureStrokeRecognitionParams?

        val values = mock(SettingsValues::class.java)
        setIntField(values, "mKeyLongpressTimeout", 300)
        setIntField(values, "mSpaceSwipeVertical", KeyboardActionListener.SWIPE_MOVE_CURSOR)
        settingsValuesField.set(Settings.getInstance(), values)
        recognitionParamsField.set(null, GestureStrokeRecognitionParams.DEFAULT)
        timerProxyField.set(null, TimerProxy.Adapter())
    }

    @AfterTest fun tearDown() {
        settingsValuesField.set(Settings.getInstance(), originalSettingsValues)
        listenerField.set(null, originalListener)
        timerProxyField.set(null, originalTimerProxy)
        recognitionParamsField.set(null, originalRecognitionParams)
    }

    @Test fun verticalDragDuringSpaceSelectionDispatchesVerticalSwipe() {
        val listener = RecordingListener()
        val tracker = newTracker(listener)
        setBooleanField(tracker, "mInSpaceSelection", true)

        invokeOnKeySwipe(tracker, 0, pointerStep * 2)

        assertEquals(listOf(2), listener.verticalSteps)
        assertTrue(listener.selectionSteps.isEmpty())
        assertEquals(pointerStep * 2, getIntField(tracker, "mStartY"))
        assertTrue(getBooleanField(tracker, "mSpaceSelectionMoved"))
    }

    @Test fun spaceSelectionGestureKeepsItsInitialDirection() {
        val listener = RecordingListener()
        val tracker = newTracker(listener)
        setBooleanField(tracker, "mInSpaceSelection", true)

        invokeOnKeySwipe(tracker, 0, pointerStep * 2)
        invokeOnKeySwipe(tracker, pointerStep * 2, pointerStep * 2)

        assertEquals(listOf(2), listener.verticalSteps)
        assertTrue(listener.selectionSteps.isEmpty())
    }

    private fun newTracker(listener: KeyboardActionListener): PointerTracker {
        listenerField.set(null, listener)
        return PointerTracker::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).apply {
            isAccessible = true
        }.newInstance(0) as PointerTracker
    }

    private fun invokeOnKeySwipe(tracker: PointerTracker, x: Int, y: Int) {
        PointerTracker::class.java.getDeclaredMethod(
            "onKeySwipe",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Long::class.javaPrimitiveType,
        ).apply { isAccessible = true }.invoke(tracker, Constants.CODE_SPACE, x, y, 0L)
    }

    private val pointerStep: Int
        get() = PointerTracker::class.java.getDeclaredField("sPointerStep").apply {
            isAccessible = true
        }.getInt(null)

    private fun setIntField(target: Any, name: String, value: Int) {
        target.javaClass.getDeclaredField(name).apply { isAccessible = true }.setInt(target, value)
    }

    private fun getIntField(target: Any, name: String): Int =
        PointerTracker::class.java.getDeclaredField(name).apply { isAccessible = true }.getInt(target)

    private fun setBooleanField(target: Any, name: String, value: Boolean) {
        PointerTracker::class.java.getDeclaredField(name).apply { isAccessible = true }.setBoolean(target, value)
    }

    private fun getBooleanField(target: Any, name: String): Boolean =
        PointerTracker::class.java.getDeclaredField(name).apply { isAccessible = true }.getBoolean(target)

    private class RecordingListener : KeyboardActionListener.Adapter() {
        val verticalSteps = mutableListOf<Int>()
        val selectionSteps = mutableListOf<Int>()

        override fun onVerticalSpaceSwipe(steps: Int): Boolean {
            verticalSteps.add(steps)
            return true
        }

        override fun onMoveSpaceSelection(steps: Int): Boolean {
            selectionSteps.add(steps)
            return true
        }
    }
}
