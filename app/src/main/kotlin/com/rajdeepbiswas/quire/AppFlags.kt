package com.rajdeepbiswas.quire

import com.rajdeepbiswas.quire.core.common.FeatureFlags
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

class BuildConfigFlags @Inject constructor() : FeatureFlags {
    override val debugTools: Boolean = BuildConfig.FLAG_DEBUG_TOOLS
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FlagsModule {
    @Binds abstract fun flags(impl: BuildConfigFlags): FeatureFlags
}
