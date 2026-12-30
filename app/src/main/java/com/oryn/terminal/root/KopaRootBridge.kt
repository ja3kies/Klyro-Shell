package com.oryn.terminal.root

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.widget.Toast
import com.oryn.terminal.BuildConfig
import com.oryn.terminal.core.OrynPaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rikka.shizuku.Shizuku
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Bridges the in-terminal `su` shim to a Shizuku-hosted root service.
 *
 * The Shizuku server process typically runs in the global mount namespace
 * where the Magisk runtime is visible, unlike app processes on devices whose
 * fork hides that runtime. The guest shim talks to a loopback socket owned
 * by Kopa; a per-install token in the private home directory authenticates it.
 */
object KopaRootBridge {

    enum class State { NO_SERVER, NO_PERMISSION, BINDING, READY, ERROR }

    private val _state = MutableStateFlow(State.NO_SERVER)
    val state: StateFlow<State> = _state

    private val _permissionGranted = MutableStateFlow(false)
    val permissionGranted: StateFlow<Boolean> = _permissionGranted

    private val _serverUid = MutableStateFlow(-1)
    val serverUid: StateFlow<Int> = _serverUid

    private const val TAG = "KopaRootBridge"
    private const val REQUEST_CODE = 1
    private const val ENV_FILE = ".kopa-root-env"

    private val initialized = AtomicBoolean(false)
    @Volatile private var appContext: Context? = null
    @Volatile private var service: IKopaRootService? = null
    private var userServiceArgs: Shizuku.UserServiceArgs? = null
    private var serverSocket: ServerSocket? = null
    private var port: Int = -1
    private var token: String = ""

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val connected = binder?.let { IKopaRootService.Stub.asInterface(it) }
            if (connected == null) {
                Log.w(TAG, "Shizuku root service returned no binder.")
                _state.value = State.NO_PERMISSION
                return
            }
            service = connected
            Log.i(TAG, "user service connected")
            runCatching { startSocketServer() }
                .onFailure { Log.w(TAG, "socket server start failed.", it) }
            val wasReady = _state.value == State.READY
            _state.value = State.READY
            _serverUid.value = runCatching { Shizuku.getUid() }.getOrDefault(-1)
            if (!wasReady) {
                toast(
                    if (_serverUid.value == 0) "Shizuku root ready — su works in terminal"
                    else "Shizuku connected (not root) — start it as root for su"
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.i(TAG, "user service disconnected")
            teardown("disconnected")
        }
    }

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        appContext = context.applicationContext
        RootEnvironment.detect(context.applicationContext)
        Log.i(TAG, "init: manager=${RootEnvironment.managerKind}")
        runCatching { Shizuku.addBinderReceivedListener { refresh() } }
            .onFailure { Log.w(TAG, "addBinderReceivedListener failed.", it) }
        runCatching {
            Shizuku.addBinderDeadListener {
                Log.i(TAG, "binder dead")
                teardown("binder dead")
                refresh()
            }
        }.onFailure { Log.w(TAG, "addBinderDeadListener failed.", it) }
        runCatching {
            Shizuku.addRequestPermissionResultListener { _, grantResult ->
                Log.i(TAG, "permission result: $grantResult")
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    _permissionGranted.value = true
                    refresh()
                } else {
                    _permissionGranted.value = false
                    if (_state.value != State.READY) _state.value = State.NO_PERMISSION
                    toast("Shizuku permission denied")
                }
            }
        }.onFailure { Log.w(TAG, "addRequestPermissionResultListener failed.", it) }
        refresh()
    }

    fun refresh() {
        val context = appContext ?: return
        val ping = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        _serverUid.value = if (ping) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        Log.i(TAG, "refresh: ping=$ping state=${_state.value}")
        if (!ping) {
            _permissionGranted.value = false
            if (service != null) teardown("binder gone")
            _state.value = State.NO_SERVER
            return
        }
        val granted = runCatching { Shizuku.checkSelfPermission() }
            .getOrDefault(PackageManager.PERMISSION_DENIED) == PackageManager.PERMISSION_GRANTED
        _permissionGranted.value = granted
        if (!granted) {
            Log.i(TAG, "refresh: permission denied")
            if (service != null) teardown("permission revoked")
            _state.value = State.NO_PERMISSION
            return
        }
        Log.i(TAG, "refresh: ping=true granted=true state=${_state.value}")
        if (service != null) {
            _state.value = State.READY
            return
        }
        val bindingSince = bindRequestedAt
        if (_state.value == State.BINDING && bindingSince > 0 &&
            System.currentTimeMillis() - bindingSince < 15_000
        ) {
            return
        }
        if (_state.value == State.BINDING && bindingSince > 0) {
            Log.w(TAG, "bind stuck for >15s, retrying")
            userServiceArgs?.let { args ->
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            }
        }
        bind(context)
    }

    private fun toast(message: String) {
        val context = appContext ?: return
        Handler(Looper.getMainLooper()).post {
            runCatching { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
        }
    }

    fun requestPermission() {
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
    }

    @Volatile private var bindRequestedAt: Long = 0

    private fun bind(context: Context) {
        Log.i(TAG, "binding user service")
        bindRequestedAt = System.currentTimeMillis()
        _state.value = State.BINDING
        val args = Shizuku.UserServiceArgs(
            ComponentName(context, KopaRootService::class.java.name)
        ).processNameSuffix("root").debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
        userServiceArgs = args
        runCatching { Shizuku.bindUserService(args, connection) }
            .onFailure {
                Log.w(TAG, "Failed to bind Shizuku root service.", it)
                _state.value = State.ERROR
            }
    }

    private fun teardown(reason: String) {
        Log.i(TAG, "Shizuku root bridge teardown: $reason")
        service = null
        val args = userServiceArgs
        val context = appContext
        if (args != null && context != null) {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
        stopSocketServer()
        if (_state.value == State.READY || _state.value == State.BINDING) {
            _state.value = State.NO_SERVER
        }
    }

    // ---------- loopback socket server for the guest su shim ----------

    private fun startSocketServer() {
        val context = appContext ?: return
        if (serverSocket != null) {
            writeEnvFile(context)
            return
        }
        try {
            token = ByteArray(16).also { SecureRandom().nextBytes(it) }
                .joinToString("") { "%02x".format(it) }
            val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
            serverSocket = server
            port = server.localPort
            writeEnvFile(context)
            thread(name = "kopa-root-accept", isDaemon = true) {
                while (!server.isClosed) {
                    try {
                        val client = server.accept()
                        thread(name = "kopa-root-client", isDaemon = true) {
                            handleClient(client)
                        }
                    } catch (closed: IOException) {
                        break
                    }
                }
            }
        } catch (failure: IOException) {
            Log.w(TAG, "Could not start root bridge socket.", failure)
        }
    }

    private fun stopSocketServer() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        port = -1
        appContext?.let { deleteEnvFile(it) }
    }

    private sealed interface Frame {
        data class Data(val bytes: ByteArray, val stderr: Boolean) : Frame
        data class Exit(val code: Int) : Frame
        object Poison : Frame
    }

    private fun handleClient(client: Socket) {
        val rootService = service
        client.use { socket ->
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val output = BufferedOutputStream(socket.getOutputStream())
            val queue = LinkedBlockingQueue<Frame>()
            val writer = thread(name = "kopa-root-writer", isDaemon = true) {
                try {
                    while (true) {
                        when (val frame = queue.take()) {
                            is Frame.Data -> {
                                writeFrame(output, if (frame.stderr) "ERR" else "OUT", frame.bytes)
                            }
                            is Frame.Exit -> {
                                output.write(("EXIT " + frame.code + "\n").toByteArray(StandardCharsets.UTF_8))
                                output.flush()
                                return@thread
                            }
                            Frame.Poison -> return@thread
                        }
                    }
                } catch (_: Exception) {
                    // Guest went away; the reader side cleans up.
                } finally {
                    runCatching { output.flush() }
                }
            }
            fun fail(code: Int, message: String) {
                runCatching {
                    writeFrame(output, "ERR", message.toByteArray(StandardCharsets.UTF_8))
                    output.write(("EXIT $code\n").toByteArray(StandardCharsets.UTF_8))
                    output.flush()
                }
            }
            try {
                val authLine = readLine(input) ?: return
                if (authLine != "AUTH $token") {
                    synchronized(output) {
                        output.write("ERR\n".toByteArray(StandardCharsets.UTF_8))
                        output.flush()
                    }
                    return
                }
                synchronized(output) {
                    output.write("OK\n".toByteArray(StandardCharsets.UTF_8))
                    output.flush()
                }
                if (rootService == null) {
                    fail(127, "Kopa: Shizuku root service is not connected.\n")
                    return
                }
                when (readLine(input)) {
                    "EXEC" -> {
                        val commandLine = readLine(input) ?: return
                        if (!commandLine.startsWith("CMDB64 ")) {
                            fail(127, "Kopa: malformed root bridge request.\n")
                            return
                        }
                        val command = String(
                            Base64.decode(commandLine.removePrefix("CMDB64 "), Base64.DEFAULT),
                            StandardCharsets.UTF_8
                        )
                        val callback = queueCallback(queue, 0)
                        rootService.execStreaming(command, callback)
                        // Writer forwards until EXIT frame, then closes via finally below.
                        writer.join()
                    }
                    "SHELL" -> {
                        val callback = queueCallback(queue, -1)
                        val sessionId = rootService.openShell(callback)
                        if (sessionId < 0) {
                            writer.join(2000)
                            return
                        }
                        try {
                            while (true) {
                                val header = readLine(input) ?: break
                                if (!header.startsWith("IN ")) break
                                val length = header.removePrefix("IN ").trim().toIntOrNull() ?: break
                                val data = ByteArray(length)
                                input.readFully(data)
                                rootService.writeShellInput(sessionId, data)
                            }
                        } catch (_: Exception) {
                            // Guest closed the connection.
                        } finally {
                            runCatching { rootService.closeShell(sessionId) }
                        }
                        queue.offer(Frame.Poison)
                        writer.join(2000)
                    }
                    else -> fail(127, "Kopa: malformed root bridge request.\n")
                }
            } catch (_: Exception) {
                queue.offer(Frame.Poison)
            }
        }
    }

    private fun queueCallback(queue: LinkedBlockingQueue<Frame>, @Suppress("UNUSED_PARAMETER") expected: Int) =
        object : IKopaRootCallback.Stub() {
            override fun onOutput(sessionId: Int, data: ByteArray, stderr: Boolean) {
                queue.offer(Frame.Data(data, stderr))
            }

            override fun onExit(sessionId: Int, code: Int) {
                queue.offer(Frame.Exit(code))
            }
        }

    private fun writeFrame(output: OutputStream, kind: String, bytes: ByteArray) {
        synchronized(output) {
            output.write("$kind ${bytes.size}\n".toByteArray(StandardCharsets.UTF_8))
            output.write(bytes)
            output.flush()
        }
    }

    private fun readLine(input: DataInputStream): String? {
        val line = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) return if (line.isEmpty()) null else line.toString()
            if (value == '\n'.code) return line.toString()
            line.append(value.toChar())
        }
    }

    // ---------- env file consumed by the guest su shim ----------

    private fun homeDir(context: Context): File =
        OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir)).home

    private fun writeEnvFile(context: Context) {
        if (port <= 0 || token.isEmpty()) return
        try {
            val target = File(homeDir(context), ENV_FILE)
            val content = "KOPA_ROOT_PORT=$port\nKOPA_ROOT_TOKEN=$token\n"
            Files.write(target.toPath(), content.toByteArray(StandardCharsets.UTF_8))
            runCatching {
                Files.setPosixFilePermissions(
                    target.toPath(),
                    PosixFilePermissions.fromString("rw-------")
                )
            }.onFailure {
                target.setReadable(false, false)
                target.setReadable(true, true)
            }
        } catch (failure: Exception) {
            Log.w(TAG, "Could not write root bridge env file.", failure)
        }
    }

    private fun deleteEnvFile(context: Context) {
        runCatching { File(homeDir(context), ENV_FILE).delete() }
    }
}
