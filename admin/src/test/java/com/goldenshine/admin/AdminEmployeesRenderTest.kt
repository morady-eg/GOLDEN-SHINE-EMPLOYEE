package com.goldenshine.admin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

/** Renders الموظفون and ملف الموظف from the build at 1080x2400 / 480 dpi (360x800 dp). */
class AdminEmployeesRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(
            xdpi = 480,
            ydpi = 480,
            density = Density.XXHIGH,
            softButtons = false,
        ),
    )

    private val people = listOf(
        EmployeeRow("1", "إسلام شريف أبوسمره", "01234567890", "technician", "فني", "", "وردية 11 م", "المستشفى السعودي الالماني بالإسكندرية", true, 9),
        EmployeeRow("2", "إبراهيم عصام عشرى", "01234567891", "technician", "فني", "فني", "وردية 9 ص", "فندق مارسيليا بالمندرة (شارع الملك)", true, 11),
        EmployeeRow("3", "أحمد شعبان", "01234567892", "general_supervisor", "المشرف العام", "مشرف عام", "وردية 9 ص", "كل المواقع", true, 12),
        EmployeeRow("4", "مصطفى صلاح مصطفى", "01234567893", "technician", "فني", "", "وردية 12 ص", "فندق ريدسون بلو الاسكندرية", true, 8),
    )

    private fun snapshot(content: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdminTheme { content() }
            }
        }
    }

    @Test
    fun employeesList() {
        snapshot {
            AdminEmployeesScreen(load = { _, _ -> EmployeePage(people.size, people) }, onOpen = {}, onBack = {}, unread = 3)
        }
    }

    @Test
    fun employeeFile() {
        snapshot {
            AdminEmployeeFileScreen(person = people[0], onBack = {}, unread = 3)
        }
    }
}
