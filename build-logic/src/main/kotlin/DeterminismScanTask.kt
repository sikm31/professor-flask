import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Token scan of engine/rng production sources for non-deterministic constructs that detekt's
 * ForbiddenImport/ForbiddenMethodCall cannot express: Float/Double types, floating-point literals,
 * random/time sources used without an import. Comments and string literals are ignored.
 */
@DisableCachingByDefault(because = "Cheap text scan")
abstract class DeterminismScanTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    private val rules = listOf(
        Regex("""\b(Float|Double|FloatArray|DoubleArray)\b""") to "Float/Double are forbidden (integers only)",
        Regex("""\b\d+\.\d+([eE][+-]?\d+)?[fF]?\b|\b\d+[fF]\b|\b\d+[eE][+-]?\d+\b""") to "floating-point literal",
        Regex("""\.(toFloat|toDouble)\(""") to "conversion to Float/Double",
        Regex("""\bkotlin\.random\b|\bjava\.util\.Random\b|\bThreadLocalRandom\b|\bMath\.random\b|\bRandom\s*\(""") to "random source other than :shared:rng",
        Regex("""\bSystem\.(currentTimeMillis|nanoTime)\b|\bjava\.time\b|\bkotlin\.time\.(Clock|TimeSource)\b""") to "time source",
    )

    @TaskAction
    fun scan() {
        val violations = mutableListOf<String>()
        sources.files.filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val text = stripCommentsAndStrings(file.readText())
            text.lines().forEachIndexed { index, line ->
                rules.forEach { (regex, message) ->
                    if (regex.containsMatchIn(line)) {
                        violations += "${file.path}:${index + 1}: $message -> ${line.trim()}"
                    }
                }
            }
        }
        if (violations.isNotEmpty()) {
            throw GradleException("Determinism violations:\n" + violations.joinToString("\n") { " - $it" })
        }
    }

    /** Replaces comments and string/char literal contents with spaces, keeping line structure. */
    private fun stripCommentsAndStrings(src: String): String {
        val out = StringBuilder(src.length)
        var i = 0
        while (i < src.length) {
            val c = src[i]
            when {
                src.startsWith("//", i) -> {
                    while (i < src.length && src[i] != '\n') { out.append(' '); i++ }
                }
                src.startsWith("/*", i) -> {
                    val end = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
                    while (i < end) { out.append(if (src[i] == '\n') '\n' else ' '); i++ }
                }
                src.startsWith("\"\"\"", i) -> {
                    val end = src.indexOf("\"\"\"", i + 3).let { if (it < 0) src.length else it + 3 }
                    while (i < end) { out.append(if (src[i] == '\n') '\n' else ' '); i++ }
                }
                c == '"' -> {
                    out.append(' '); i++
                    while (i < src.length && src[i] != '"' && src[i] != '\n') {
                        if (src[i] == '\\') { out.append(' '); i++ }
                        if (i < src.length) { out.append(' '); i++ }
                    }
                    if (i < src.length && src[i] == '"') { out.append(' '); i++ }
                }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }
}
