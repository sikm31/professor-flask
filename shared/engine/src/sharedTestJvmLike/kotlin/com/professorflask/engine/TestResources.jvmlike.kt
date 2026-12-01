package com.professorflask.engine

/** Shared by jvmTest, androidHostTest and androidInstrumentedTest: reads from the class path. */
actual fun readTestResource(path: String): String {
    val stream = checkNotNull(object {}.javaClass.classLoader?.getResourceAsStream(path)) {
        "Test resource not found: $path"
    }
    return stream.use { it.readBytes().decodeToString() }
}
