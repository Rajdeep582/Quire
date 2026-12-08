package com.rajdeepbiswas.quire.feature.calendar

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rajdeepbiswas.quire.core.navigation.CalendarKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.EventDetailKey
import com.rajdeepbiswas.quire.core.navigation.EventEditorKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object CalendarEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) {
            entry<CalendarKey> { key -> CalendarRoute(key.epochDay) }
            entry<EventDetailKey> { key ->
                EventDetailRoute(hiltViewModel<EventDetailViewModel, EventDetailViewModel.Factory>(key = "${key.id}-${key.occurrence}") { it.create(key.id, key.occurrence) })
            }
            entry<EventEditorKey> { key ->
                EventEditorRoute(hiltViewModel<EventEditorViewModel, EventEditorViewModel.Factory>(key = key.toString()) { it.create(key) })
            }
        }
    }
}
