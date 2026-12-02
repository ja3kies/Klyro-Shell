package com.oryn.terminal

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oryn.terminal.core.KlyroDiagnostics
import com.oryn.terminal.core.OrynPaths
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keeps a SAF write independent of Activity recreation without retaining the Activity. */
internal class KlyroFileExportModel(application: Application) : AndroidViewModel(application) {
    sealed interface Transfer {
        data object Idle : Transfer
        data object Writing : Transfer
        data class Finished(val message: String) : Transfer
    }

    private val _transfer = MutableStateFlow<Transfer>(Transfer.Idle)
    val transfer = _transfer.asStateFlow()

    fun export(relativePath: String, destination: Uri) {
        if (!_transfer.compareAndSet(Transfer.Idle, Transfer.Writing)) return
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                val transferContext = currentCoroutineContext()
                try {
                    val home = OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir)).home
                    KlyroFileSafety.exportTo(home, relativePath, { mode ->
                        context.contentResolver.openOutputStream(destination, mode)
                            ?: throw IOException("Unable to open destination")
                    }) { transferContext.ensureActive() }
                    "File exported"
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    val cause = if (error is KlyroFileSafety.InvalidExportSource) error.message
                        else KlyroDiagnostics.storageFailure(error)
                    // A provider write is not atomic. Never delete a user document on failure.
                    "Export failed. The destination may be incomplete. $cause"
                }
            }
            _transfer.value = Transfer.Finished(message)
        }
    }

    fun consume(result: Transfer.Finished): Boolean = _transfer.compareAndSet(result, Transfer.Idle)
}
