package com.professorflask.engine

/**
 * Reads a UTF-8 text file from the shared test resources (`shared/engine/src/sharedTestResources`),
 * the same files on every test target. [path] is relative to that folder, e.g. `golden/level0.txt`.
 */
expect fun readTestResource(path: String): String
