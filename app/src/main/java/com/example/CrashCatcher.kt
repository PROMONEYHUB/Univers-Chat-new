package com.example

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Global crash catcher installed in the Application class for debug builds.
 * Saves the exception class, message, and full stack trace to SharedPreferences.
 */
object CrashCatcher {
    private const val PREFS_NAME = "univers_crash_catcher_prefs"
    private const val KEY_EXCEPTION_CLASS = "exception_class"
    private const val KEY_MESSAGE = "message"
    private const val KEY_STACK_TRACE = "stack_trace"
    private const val KEY_HAS_CRASH = "has_crash"

    @Immutable
    data class SavedCrash(
        val exceptionClass: String,
        val message: String,
        val stackTrace: String
    )

    fun install(application: Context) {
        if (!BuildConfig.DEBUG) return

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("CrashCatcher", "Uncaught exception intercepted on thread ${thread.name}: ${throwable.message}", throwable)
            runCatching {
                saveCrash(application, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun saveCrash(context: Context, throwable: Throwable) {
        if (!BuildConfig.DEBUG) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stackTrace = Log.getStackTraceString(throwable)
        prefs.edit()
            .putBoolean(KEY_HAS_CRASH, true)
            .putString(KEY_EXCEPTION_CLASS, throwable.javaClass.name)
            .putString(KEY_MESSAGE, throwable.message ?: "")
            .putString(KEY_STACK_TRACE, stackTrace)
            .commit()
    }

    fun getSavedCrash(context: Context): SavedCrash? {
        if (!BuildConfig.DEBUG) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_CRASH, false)) return null
        val stackTrace = prefs.getString(KEY_STACK_TRACE, null) ?: return null
        val exceptionClass = prefs.getString(KEY_EXCEPTION_CLASS, "Throwable") ?: "Throwable"
        val message = prefs.getString(KEY_MESSAGE, "") ?: ""
        return SavedCrash(
            exceptionClass = exceptionClass,
            message = message,
            stackTrace = stackTrace
        )
    }

    fun clearSavedCrash(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }
}

/**
 * Full-screen debug dialog displayed on next app start if a saved crash exists.
 * Provides selectable text field with stack trace, Copy button, and Clear button.
 * Only enabled in debug builds.
 */
@Composable
fun DebugCrashDialogHost() {
    if (!BuildConfig.DEBUG) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savedCrash by remember { mutableStateOf<CrashCatcher.SavedCrash?>(null) }
    LaunchedEffect(context) {
        savedCrash = withContext(Dispatchers.IO) {
            CrashCatcher.getSavedCrash(context)
        }
    }

    if (savedCrash != null) {
        val crash = savedCrash!!
        val clipboardManager = LocalClipboardManager.current
        val fullReport = remember(crash) {
            buildString {
                append("Exception: ").append(crash.exceptionClass).append("\n")
                if (crash.message.isNotBlank()) {
                    append("Message: ").append(crash.message).append("\n")
                }
                append("\nFull Stack Trace:\n").append(crash.stackTrace)
            }
        }

        Dialog(
            onDismissRequest = { /* User must clear to dismiss dialog */ },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Debug Crash Catcher",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = crash.exceptionClass,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (crash.message.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = crash.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Stack trace inside a selectable text field
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(8.dp)
                    ) {
                        SelectionContainer {
                            TextField(
                                value = fullReport,
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Action buttons: Copy & Clear
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(fullReport))
                                Toast.makeText(context, "Crash details copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copy")
                        }

                        Button(
                            onClick = {
                                savedCrash = null
                                scope.launch(Dispatchers.IO) {
                                    CrashCatcher.clearSavedCrash(context)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}
