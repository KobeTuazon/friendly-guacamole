package com.mint.ide

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.mint.ide.lang.Console
import com.mint.ide.lang.Interpreter
import com.mint.ide.lang.MintError
import com.mint.ide.lang.Stopped
import java.io.File
import java.util.concurrent.LinkedBlockingQueue

private const val MAX_LINES = 1000
private val SAMPLE = """
    // Press Run
    name = ask("Your name?")
    print("Hi {name}")

    for n in [1, 2, 3] {
        print("{n} x {n} = {n * n}")
    }
""".trimIndent() + "\n"

/** One run of a program, on its own thread. */
class Session : Console {
    private val main = Handler(Looper.getMainLooper())
    private val answers = LinkedBlockingQueue<String>()
    private val lines = ArrayDeque<String>()
    private var thread: Thread? = null

    @Volatile private var stopRequested = false
    private var updatePending = false

    var output by mutableStateOf(emptyList<String>())
        private set
    var waiting by mutableStateOf(false)
        private set
    var running by mutableStateOf(true)
        private set

    fun start(source: String) {
        // A larger stack lets deeper recursion reach the language's own limit.
        thread = Thread(null, {
            try {
                Interpreter(this).run(source)
                add("— done —")
            } catch (error: MintError) {
                add(if (error.line > 0) "Line ${error.line}: ${error.message}" else "${error.message}")
            } catch (error: Stopped) {
                add("— stopped —")
            } catch (error: OutOfMemoryError) {
                add("The program used too much memory")
            }
            main.post {
                running = false
                waiting = false
            }
        }, "mint-run", 8L * 1024 * 1024).also { it.start() }
    }

    fun stop() {
        stopRequested = true
        thread?.interrupt()
    }

    fun answer(text: String) {
        if (!waiting) return
        waiting = false
        add("› $text")
        answers.put(text)
    }

    override fun stopped() = stopRequested

    override fun print(text: String) = add(text)

    override fun ask(prompt: String): String {
        add(prompt)
        main.post { waiting = true }
        return try {
            answers.take()
        } catch (error: InterruptedException) {
            throw Stopped()
        }
    }

    /** Batches screen updates so a fast loop cannot freeze the app. */
    private fun add(text: String) {
        synchronized(lines) {
            lines.addLast(text)
            if (lines.size > MAX_LINES) lines.removeFirst()
            if (updatePending) return
            updatePending = true
        }
        main.postDelayed({
            output = synchronized(lines) {
                updatePending = false
                lines.toList()
            }
        }, 50)
    }
}

class IdeViewModel(application: Application) : AndroidViewModel(application) {
    private val root = File(application.filesDir, "projects").apply {
        if (!exists()) {
            mkdirs()
            resolve("hello.mint").writeText(SAMPLE)
        }
    }

    var folder by mutableStateOf(root)
        private set
    var entries by mutableStateOf(list(root))
        private set
    var openFile by mutableStateOf<File?>(null)
        private set
    var session by mutableStateOf<Session?>(null)
        private set

    val atRoot get() = folder == root
    val path get() = folder.relativeTo(root).path

    private fun list(directory: File) =
        directory.listFiles().orEmpty().sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))

    fun open(file: File) {
        if (file.isDirectory) show(file) else openFile = file
    }

    fun up() {
        if (!atRoot) show(folder.parentFile ?: root)
    }

    private fun show(directory: File) {
        folder = directory
        entries = list(directory)
    }

    /** Returns a message when the name cannot be used. */
    fun create(name: String, isFolder: Boolean): String? {
        val clean = name.trim()
        if (clean.isEmpty() || '/' in clean || clean.startsWith(".")) return "That name can't be used"
        val target = folder.resolve(if (isFolder || '.' in clean) clean else "$clean.mint")
        if (target.exists()) return "${target.name} already exists"
        val made = if (isFolder) target.mkdir() else target.createNewFile()
        if (!made) return "Couldn't create ${target.name}"
        show(folder)
        if (!isFolder) openFile = target
        return null
    }

    fun delete(file: File) {
        file.deleteRecursively()
        show(folder)
    }

    fun save(text: String) {
        openFile?.writeText(text)
    }

    fun closeFile() {
        openFile = null
    }

    fun run(source: String) {
        session?.stop()
        session = Session().also { it.start(source) }
    }

    fun closeConsole() {
        session?.stop()
        session = null
    }

    override fun onCleared() {
        session?.stop()
    }
}
