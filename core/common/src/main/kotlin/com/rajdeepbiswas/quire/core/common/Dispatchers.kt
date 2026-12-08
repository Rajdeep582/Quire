package com.rajdeepbiswas.quire.core.common

import javax.inject.Qualifier

enum class QuireDispatcher { IO, Default }

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Dispatcher(val value: QuireDispatcher)

/** Process-lifetime scope for work that must outlive a screen (sync triggers, auth listeners). */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
