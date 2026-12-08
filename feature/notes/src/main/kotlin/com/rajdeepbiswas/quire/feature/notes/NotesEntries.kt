package com.rajdeepbiswas.quire.feature.notes

import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.NotesKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object NotesEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) { entry<NotesKey> { NotesRoute() } }
    }
}
