package com.rajdeepbiswas.quire.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Critical user journeys covered by the Baseline Profile (docs/04-architecture.md §6). Extended per slice. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.rajdeepbiswas.quire") {
        pressHome()
        startActivityAndWait()
    }
}
