package com.adstripper

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private lateinit var btnPatchApk: Button
    private var selectedUri: Uri? = null

    private val adKeywords = listOf(
        "admob", "unityads", "applovin", "ironsource",
        "doubleclick", "googlesyndication", "facebook.ads", "vungle"
    )

    private val pickApk = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedUri = uri
            tvStatus.text = "تم اختيار الملف بنجاح"
            btnPatchApk.isEnabled = true
            log("تم اختيار: $uri")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvLog = findViewById(R.id.tvLog)
        val btnSelectApk = findViewById<Button>(R.id.btnSelectApk)
        btnPatchApk = findViewById(R.id.btnPatchApk)

        btnSelectApk.setOnClickListener {
            pickApk.launch("application/vnd.android.package-archive")
        }

        btnPatchApk.setOnClickListener {
            val uri = selectedUri ?: return@setOnClickListener
            processApk(uri)
        }
    }

    private fun processApk(uri: Uri) {
        btnPatchApk.isEnabled = false
        log("جاري فحص محتويات ملف APK...")

        Thread {
            try {
                val outFile = File(getExternalFilesDir(null), "cleaned_app.apk")
                var removedCount = 0

                contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(input).use { zis ->
                        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                            var entry: ZipEntry? = zis.nextEntry
                            while (entry != null) {
                                val nameLower = entry.name.lowercase()
                                val isAdResource = adKeywords.any { nameLower.contains(it) } &&
                                        !nameLower.endsWith(".dex") &&
                                        nameLower != "androidmanifest.xml"

                                if (isAdResource) {
                                    removedCount++
                                    runOnUiThread { log("تم حذف ملف إعلاني: ${entry!!.name}") }
                                } else if (!nameLower.startsWith("meta-inf/")) {
                                    zos.putNextEntry(ZipEntry(entry.name))
                                    zis.copyTo(zos)
                                    zos.closeEntry()
                                }
                                entry = zis.nextEntry
                            }
                        }
                    }
                }

                runOnUiThread {
                    tvStatus.text = "انتهى الفحص! تم حذف $removedCount ملف إعلاني."
                    log("تم الحفظ في:\n${outFile.absolutePath}")
                    log("ملاحظة: الخطوة القادمة هي إضافة التوقيع الرقمي وتعديل Smali/Manifest.")
                    btnPatchApk.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    log("خطأ: ${e.message}")
                    btnPatchApk.isEnabled = true
                }
            }
        }.start()
    }

    private fun log(msg: String) {
        tvLog.append("> $msg\n")
    }
}
