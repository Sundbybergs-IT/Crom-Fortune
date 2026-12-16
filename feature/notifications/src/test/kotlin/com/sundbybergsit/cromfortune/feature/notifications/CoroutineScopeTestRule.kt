package com.sundbybergsit.cromfortune.feature.notifications

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineScopeTestRule(private val setMain: Boolean = false) : TestRule {
    private lateinit var delegate: BeforeAfter
    val testDispatcher: TestDispatcher get() = delegate.testDispatcher
    val testScope: TestScope get() = delegate.testScope
    override fun apply(base: Statement, description: Description): Statement {
        delegate = BeforeAfter(base, setMain)
        return delegate
    }
    private class BeforeAfter(private val base: Statement, private val setMain: Boolean) : Statement() {
        lateinit var testDispatcher: TestDispatcher
        lateinit var testScope: TestScope
        override fun evaluate() {
            testDispatcher = UnconfinedTestDispatcher()
            testScope = TestScope(testDispatcher)
            if (setMain) Dispatchers.setMain(testDispatcher)
            try { base.evaluate() } finally { if (setMain) Dispatchers.resetMain() }
        }
    }
}
