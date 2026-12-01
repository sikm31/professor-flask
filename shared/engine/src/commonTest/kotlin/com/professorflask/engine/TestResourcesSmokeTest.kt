package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Smoke test: the shared resource folder is visible from every test target. */
class TestResourcesSmokeTest {
    @Test
    fun sharedResourceIsReadable() {
        assertEquals("professor-flask shared test resource", readTestResource("smoke/hello.txt").trim())
    }
}
