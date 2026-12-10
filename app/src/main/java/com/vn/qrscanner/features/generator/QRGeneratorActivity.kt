package com.vn.qrscanner.features.generator

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.ads.AdRequest
import com.vn.qrscanner.R
import com.vn.qrscanner.databinding.ActivityQrGeneratorBinding
import com.vn.qrscanner.extensions.android.scrollToBottom
import com.vn.qrscanner.extensions.dpToPx
import kotlinx.coroutines.launch
import java.io.IOException

/** Generator screen: draws [QrGeneratorViewModel]'s state and carries out its events. */
class QRGeneratorActivity : AppCompatActivity() {
    private val binding by lazy { ActivityQrGeneratorBinding.inflate(layoutInflater) }
    private val viewModel: QrGeneratorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        initViews()
        observeViewModel()
        binding.adView.loadAd(AdRequest.Builder().build())
    }

    private fun initViews() {
        binding.btnGenerate.setOnClickListener {
            viewModel.onGenerateClick(binding.etContent.text.toString())
        }
        binding.root.setOnClickListener { hideKeyboard() }
        binding.btnClear.setOnClickListener { binding.etContent.text = null }
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.imgShare.setOnClickListener { share() }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { state -> state.qrImage?.let(::showCode) } }
                launch { viewModel.events.collect(::handle) }
            }
        }
    }

    private fun showCode(code: Bitmap) {
        binding.imgQRCode.setImageBitmap(displayed(code))
        binding.imgShare.isVisible = true
        binding.imgQRCode.isVisible = true
    }

    private fun handle(event: GeneratorEvent) {
        when (event) {
            GeneratorEvent.EmptyContent -> Toast.makeText(this, R.string.toast_empty_content, Toast.LENGTH_SHORT).show()
            GeneratorEvent.GenerationFailed -> Toast.makeText(this, R.string.toast_io_error, Toast.LENGTH_SHORT).show()
            GeneratorEvent.HideKeyboard -> hideKeyboard()
            GeneratorEvent.CodeGenerated -> onCodeGenerated()
        }
    }

    private fun onCodeGenerated() {
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideKeyboard()
        viewModel.uiState.value.qrImage?.let { code ->
            try {
                QrShareFile.write(this, displayed(code))
            } catch (e: IOException) {
                Log.w(TAG, "Could not save the code for sharing", e)
            }
        }
        binding.contentContainer.postDelayed({ binding.contentContainer.scrollToBottom() }, SCROLL_DELAY_MS)
    }

    /** The code at the size it is shown and shared. */
    private fun displayed(code: Bitmap): Bitmap = code.scale(DISPLAY_SIZE_DP.dpToPx(), DISPLAY_SIZE_DP.dpToPx(), false)

    private fun share() {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_STREAM, QrShareFile.uri(this@QRGeneratorActivity))
                type = "image/jpeg"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.title_share_qr)))
        } catch (e: Exception) {
            Log.w(TAG, "Could not share the code", e)
            Toast.makeText(this, R.string.toast_io_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun hideKeyboard() {
        ContextCompat.getSystemService(this, InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(binding.etContent.windowToken, 0)
    }

    override fun onStop() {
        super.onStop()
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        private const val TAG = "QRGenerator"

        /** Size the code is shown and shared at. */
        private const val DISPLAY_SIZE_DP = 300

        /** Lets the image be laid out before scrolling down to it. */
        private const val SCROLL_DELAY_MS = 200L
    }
}
