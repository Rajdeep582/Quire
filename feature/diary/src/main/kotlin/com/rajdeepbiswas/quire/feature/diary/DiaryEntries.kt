package com.rajdeepbiswas.quire.feature.diary

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rajdeepbiswas.quire.core.navigation.DiaryEntryKey
import com.rajdeepbiswas.quire.core.navigation.DiaryKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object DiaryEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) {
            entry<DiaryKey> { DiaryRoute() }
            entry<DiaryEntryKey> { key ->
                DiaryEntryRoute(hiltViewModel<DiaryEntryViewModel, DiaryEntryViewModel.Factory>(key = key.toString()) { it.create(key) })
            }
        }
    }
}
