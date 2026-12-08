package com.rajdeepbiswas.quire.feature.settings

import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.ReliabilityKey
import com.rajdeepbiswas.quire.core.navigation.SettingsKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object SettingsEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) {
            entry<SettingsKey> { SettingsRoute() }
            entry<ReliabilityKey> { ReliabilityRoute() }
        }
    }
}
