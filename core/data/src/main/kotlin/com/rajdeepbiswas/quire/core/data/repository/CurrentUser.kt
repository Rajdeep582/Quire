package com.rajdeepbiswas.quire.core.data.repository

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The signed-in user's id, or null. Lets repositories derive per-user ids without the auth stack. */
fun interface CurrentUser {
    fun id(): String?
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CurrentUserModule {
    @Binds abstract fun currentUser(impl: AuthRepository): CurrentUser
}
