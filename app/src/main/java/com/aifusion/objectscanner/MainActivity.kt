package com.aifusion.objectscanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var preview: PreviewView
    private lateinit var overlay: ScannerOverlayView
    private lateinit var radar: RadarView
    private lateinit var status: TextView
    private lateinit var name: TextView
    private lateinit var meta: TextView
    private lateinit var answer: TextView
    private lateinit var question: EditText
    private lateinit var analysis: TextView
    private lateinit var sheet: View

    private var selected: VisionObject? = null
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    @Volatile private var processing = false
    @Volatile private var cameraStarting = false

    private var detectorInstance: ObjectDetector? = null

    private fun detector(): ObjectDetector = detectorInstance ?: run {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options).also { detectorInstance = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 11, 22)
        window.navigationBarColor = android.graphics.Color.rgb(5, 11, 22)
        setContentView(R.layout.activity_main)

        preview = findViewById(R.id.cameraPreview)
        overlay = findViewById(R.id.detectionOverlay)
        radar = findViewById(R.id.radarView)
        status = findViewById(R.id.systemStatus)
        name = findViewById(R.id.objectName)
        meta = findViewById(R.id.objectMeta)
        answer = findViewById(R.id.aiAnswer)
        question = findViewById(R.id.aiQuestion)
        analysis = findViewById(R.id.analysisDetails)
        sheet = findViewById(R.id.analysisSheet)

        overlay.onObjectSelected = { item ->
            selected = item
            name.text = item.title
            meta.text = "${item.category}  •  ${(item.confidence * 100).toInt()}% confidence"
            answer.text = "OBJECT SELECTED • LOCAL VISION READY"
            analysis.text = ObjectAnalysisEngine.describe(item)
        }

        findViewById<TextView>(R.id.analysisToggle).setOnClickListener {
            val item = selected
            if (item == null) {
                answer.text = "Select a detected object first."
            } else {
                analysis.text = ObjectAnalysisEngine.describe(item)
                sheet.visibility = View.VISIBLE
            }
        }
        findViewById<TextView>(R.id.closeAnalysis).setOnClickListener {
            sheet.visibility = View.GONE
        }
        question.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_NULL
            ) {
                answer.text = ObjectAnalysisEngine.answer(selected, question.text.toString())
                true
            } else false
        }

        if (hasCameraPermission()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
        }
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onResume() {
        super.onResume()
        if (::preview.isInitialized && hasCameraPermission()) startCamera()
    }

    private fun startCamera() {
        if (cameraStarting || cameraProvider != null || isFinishing || isDestroyed) return
        cameraStarting = true
        status.text = "VISION CORE • STARTING CAMERA"

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                if (isFinishing || isDestroyed) return@addListener
                val provider = future.get()
                cameraProvider = provider

                val cameraPreview = Preview.Builder().build().also {
                    it.setSurfaceProvider(preview.surfaceProvider)
                }
                val analysisUseCase = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysisUseCase.setAnalyzer(cameraExecutor) { analyzeFrame(it) }

                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    cameraPreview,
                    analysisUseCase
                )
                status.text = "VISION CORE • CAMERA ONLINE • ON-DEVICE AI"
            } catch (error: Exception) {
                cameraProvider = null
                status.text = "CAMERA ERROR • ${error.message ?: "Unable to start"}"
            } finally {
                cameraStarting = false
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeFrame(proxy: ImageProxy) {
        if (processing) {
            proxy.close()
            return
        }
        val mediaImage = proxy.image
        if (mediaImage == null) {
            proxy.close()
            return
        }

        processing = true
        try {
            val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
            detector().process(input)
                .addOnSuccessListener { detected ->
                    val objects = detected.map { obj ->
                        val label = obj.labels.maxByOrNull { it.confidence }
                        VisionObject(
                            obj.boundingBox,
                            label?.text ?: "Unknown object",
                            label?.text ?: "Unclassified",
                            label?.confidence ?: 0.0f
                        )
                    }
                    val rotation = proxy.imageInfo.rotationDegrees
                    val sourceWidth = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
                    val sourceHeight = if (rotation == 90 || rotation == 270) proxy.width else proxy.height

                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        overlay.submit(objects, sourceWidth, sourceHeight)
                        radar.update(objects, sourceWidth, sourceHeight)
                        if (selected != null && objects.none { it.title == selected?.title }) {
                            selected = null
                            name.text = "NO OBJECT SELECTED"
                            meta.text = "Tap a detected object"
                            answer.text = "LOCAL VISION INTELLIGENCE READY"
                        }
                    }
                }
                .addOnFailureListener { error ->
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            status.text = "AI DETECTOR ERROR • ${error.message ?: "Unknown"}"
                        }
                    }
                }
                .addOnCompleteListener {
                    processing = false
                    proxy.close()
                }
        } catch (error: Exception) {
            processing = false
            proxy.close()
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    status.text = "FRAME ERROR • ${error.message ?: "Unable to process"}"
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else if (requestCode == 100) {
            status.text = "CAMERA PERMISSION REQUIRED"
        }
    }

    override fun onStop() {
        cameraProvider?.unbindAll()
        cameraProvider = null
        cameraStarting = false
        super.onStop()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        cameraProvider = null
        cameraExecutor.shutdown()
        detectorInstance?.close()
        detectorInstance = null
        super.onDestroy()
    }
}
