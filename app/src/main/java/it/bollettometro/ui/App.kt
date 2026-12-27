package it.bollettometro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.bollettometro.MainViewModel
import it.bollettometro.Screen

@Composable
fun App(vm: MainViewModel) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Orange, surface = Background)) {
        val data by vm.data.collectAsStateWithLifecycle()
        BackHandler(enabled = vm.stack.size > 1) { vm.back() }
        key(vm.screen) {
            when (val s = vm.screen) {
                Screen.Home -> HomeScreen(vm, data)
                Screen.NewBill -> NewBillScreen(vm, data)
                Screen.Photo -> PhotoScreen(vm)
                Screen.BillData -> BillDataScreen(vm)
                Screen.Readings -> ReadingsScreen(vm, data)
                is Screen.Summary -> SummaryScreen(vm, data, s.billId)
                Screen.History -> HistoryScreen(vm, data)
                is Screen.Detail -> DetailScreen(vm, data, s.billId)
                Screen.Calendar -> CalendarScreen(vm, data)
                Screen.Apartments -> ApartmentsScreen(vm, data)
                Screen.ApartmentEdit -> ApartmentScreen(vm, data)
                is Screen.Contacts -> ContactsScreen(vm, data, s.pickFor)
                Screen.ContactEdit -> ContactScreen(vm, data)
                Screen.Surprise -> SurpriseScreen(vm)
            }
        }
    }
}
