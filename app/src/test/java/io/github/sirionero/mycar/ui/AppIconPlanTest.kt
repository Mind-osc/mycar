package io.github.sirionero.mycar.ui

import io.github.sirionero.mycar.ui.AppIconPlan.State
import org.junit.Assert.assertEquals
import org.junit.Test

class AppIconPlanTest {

    @Test
    fun nothingSetIsClassic() {
        assertEquals(AppIcon.CLASSIC, AppIconPlan.current(emptyMap()))
        assertEquals(AppIcon.CLASSIC, AppIconPlan.current(AppIcon.entries.associateWith { State.AS_MANIFEST }))
    }

    @Test
    fun exactlyTheChosenOneIsOn() {
        for (chosen in AppIcon.entries) {
            val states = AppIconPlan.statesFor(chosen)
            assertEquals(AppIcon.entries.toSet(), states.map { it.first }.toSet())
            assertEquals(listOf(chosen), states.filter { (icon, state) -> AppIconPlan.isOn(icon, state) }.map { it.first })
            assertEquals(chosen, AppIconPlan.current(states.toMap()))
        }
    }

    @Test
    fun theChosenOneIsTurnedOnFirst() {
        // Never a moment with no myCar in the launcher.
        for (chosen in AppIcon.entries) assertEquals(chosen, AppIconPlan.statesFor(chosen).first().first)
    }

    @Test
    fun backToClassicIsTheManifestAgain() {
        assertEquals(AppIcon.entries.map { State.AS_MANIFEST }, AppIconPlan.statesFor(AppIcon.CLASSIC).map { it.second })
        val roger = AppIconPlan.statesFor(AppIcon.ROGER).toMap()
        assertEquals(State.ON, roger[AppIcon.ROGER])
        assertEquals(State.OFF, roger[AppIcon.CLASSIC])
        assertEquals(State.AS_MANIFEST, roger[AppIcon.MONOKAI])
    }
}
