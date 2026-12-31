package com.nvgps.app.dashcam

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Grabadora de la cámara trasera para el modo dashcam. Usa Camera2 y
 * MediaRecorder del sistema, sin dependencias externas. No muestra vista
 * previa: la sesión de captura escribe directamente en el archivo de vídeo.
 *
 * En Android 10 o superior el vídeo se guarda en Movies/Noriq mediante
 * MediaStore. En versiones anteriores se guarda en la carpeta privada de
 * vídeos de la app.
 */
class DashcamRecorder(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("NoriqDashcam").apply { start() }
    private val handler = Handler(thread.looper)
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var mediaRecorder: MediaRecorder? = null
    private var pendingUri: Uri? = null
    private var pendingFd: ParcelFileDescriptor? = null
    @Volatile
    private var active = false
    private var listener: ((Boolean) -> Unit)? = null

    /** Empieza a grabar. [onState] recibe true cuando la grabación está activa. */
    fun start(onState: (Boolean) -> Unit) {
        if (active) {
            onState(true)
            return
        }
        if (!hasPermission(appContext) ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onState(false)
            return
        }
        val manager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (manager == null) {
            onState(false)
            return
        }
        val cameraId = pickCamera(manager)
        if (cameraId == null) {
            onState(false)
            return
        }
        val characteristics = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        val orientation = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val size = pickSize(characteristics)
        active = true
        listener = onState
        try {
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (!active) {
                            runCatching { camera.close() }
                            return
                        }
                        cameraDevice = camera
                        startRecorder(camera, orientation, size)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        fail(camera)
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        fail(camera)
                    }
                },
                handler,
            )
        } catch (error: Exception) {
            active = false
            fail(null)
        }
    }

    /** Detiene la grabación y guarda el vídeo. */
    fun stop() {
        if (!active && cameraDevice == null && mediaRecorder == null) return
        active = false
        releaseSession()
        notify(false)
    }

    /** Detiene la grabación y libera el hilo de la cámara. */
    fun release() {
        stop()
        thread.quitSafely()
    }

    private fun startRecorder(camera: CameraDevice, orientation: Int, size: Size) {
        try {
            val path = prepareOutput()
            @Suppress("DEPRECATION")
            val recorder = MediaRecorder()
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            recorder.setVideoSize(size.width, size.height)
            recorder.setVideoFrameRate(30)
            recorder.setVideoEncodingBitRate(VIDEO_BIT_RATE)
            recorder.setOrientationHint(orientation)
            val descriptor = pendingFd
            if (descriptor != null) {
                recorder.setOutputFile(descriptor.fileDescriptor)
            } else {
                recorder.setOutputFile(path)
            }
            recorder.prepare()
            mediaRecorder = recorder
            val surface = recorder.surface
            val callback = object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (!active) {
                        runCatching { session.close() }
                        return
                    }
                    try {
                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
                        request.addTarget(surface)
                        session.setRepeatingRequest(request.build(), null, handler)
                        captureSession = session
                        recorder.start()
                        notify(true)
                    } catch (error: Exception) {
                        fail(camera)
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    fail(camera)
                }
            }
            @Suppress("DEPRECATION")
            camera.createCaptureSession(listOf(surface), callback, handler)
        } catch (error: Exception) {
            fail(camera)
        }
    }

    private fun releaseSession() {
        runCatching { captureSession?.stopRepeating() }
        runCatching { captureSession?.abortCaptures() }
        runCatching { captureSession?.close() }
        captureSession = null
        val recorder = mediaRecorder
        mediaRecorder = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        finishOutput()
        runCatching { cameraDevice?.close() }
        cameraDevice = null
    }

    private fun fail(camera: CameraDevice?) {
        active = false
        if (camera != null) runCatching { camera.close() }
        runCatching { captureSession?.close() }
        captureSession = null
        val recorder = mediaRecorder
        mediaRecorder = null
        if (recorder != null) {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        val uri = pendingUri
        pendingUri = null
        closePendingFd()
        if (uri != null) {
            runCatching { appContext.contentResolver.delete(uri, null, null) }
        }
        if (cameraDevice !== camera) {
            runCatching { cameraDevice?.close() }
        }
        cameraDevice = null
        notify(false)
    }

    private fun notify(recording: Boolean) {
        val callback = listener
        if (callback != null) {
            mainHandler.post { callback(recording) }
        }
    }

    private fun prepareOutput(): String? {
        val name = "noriq_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        pendingUri = null
        closePendingFd()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/Noriq",
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = runCatching {
                appContext.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                val descriptor = runCatching {
                    appContext.contentResolver.openFileDescriptor(uri, "w")
                }.getOrNull()
                if (descriptor != null) {
                    pendingUri = uri
                    pendingFd = descriptor
                    return null
                }
                runCatching { appContext.contentResolver.delete(uri, null, null) }
            }
        }
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
        val dir = File(base, "Noriq").apply { mkdirs() }
        return File(dir, name).absolutePath
    }

    private fun closePendingFd() {
        val descriptor = pendingFd
        pendingFd = null
        if (descriptor != null) {
            runCatching { descriptor.close() }
        }
    }

    private fun finishOutput() {
        val uri = pendingUri
        pendingUri = null
        closePendingFd()
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                appContext.contentResolver.update(uri, values, null, null)
            }
        }
    }

    private fun pickCamera(manager: CameraManager): String? {
        val ids = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())
        return ids.firstOrNull { id ->
            runCatching {
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            }.getOrDefault(false)
        } ?: ids.firstOrNull()
    }

    private fun pickSize(characteristics: CameraCharacteristics?): Size {
        val sizes = characteristics
            ?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(MediaRecorder::class.java)
            ?.toList()
            .orEmpty()
        if (sizes.isEmpty()) return Size(1280, 720)
        val preferred = sizes.filter { it.width in 640..1920 && it.height in 480..1080 }
        return preferred.maxByOrNull { it.width * it.height } ?: sizes.minByOrNull { it.width * it.height }!!
    }

    companion object {
        private const val VIDEO_BIT_RATE = 4_000_000

        fun hasPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
    }
}
