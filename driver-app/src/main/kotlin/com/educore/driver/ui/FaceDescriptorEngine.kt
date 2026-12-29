package com.educore.driver.ui

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Extracts exact 128-D @vladmandic/face-api descriptors locally from APK-bundled models
 * (`assets/faceapi/`), matching the School ERP's `face_descriptors` table with zero external API keys.
 */
class FaceDescriptorEngine(private val appContext: Context) {

    private var webView: WebView? = null
    private val readyDeferred = CompletableDeferred<Boolean>()
    private val pendingCalls = ConcurrentHashMap<String, CompletableDeferred<List<Double>?>>()
    private var initStarted = false

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun ensureInitialized(): Boolean = withContext(Dispatchers.Main) {
        if (readyDeferred.isCompleted) return@withContext readyDeferred.await()
        if (!initStarted) {
            initStarted = true
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(appContext))
                .build()

            val wv = WebView(appContext.applicationContext).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onEngineReady(ok: Boolean) {
                            if (!readyDeferred.isCompleted) readyDeferred.complete(ok)
                        }

                        @JavascriptInterface
                        fun onDescriptorResult(callId: String, jsonArrayOrEmpty: String) {
                            val def = pendingCalls.remove(callId) ?: return
                            val vec = if (jsonArrayOrEmpty.isBlank()) {
                                null
                            } else {
                                runCatching {
                                    val arr = JSONArray(jsonArrayOrEmpty)
                                    if (arr.length() == 128) List(128) { i -> arr.getDouble(i) } else null
                                }.getOrNull()
                            }
                            def.complete(vec)
                        }
                    },
                    "FaceBridge"
                )
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.host == WebViewAssetLoader.DEFAULT_DOMAIN) {
                            return assetLoader.shouldInterceptRequest(url)
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                loadDataWithBaseURL(
                    "https://localhost/",
                    EXTRACTOR_HTML,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
            webView = wv
        }
        withTimeoutOrNull(25_000L) { readyDeferred.await() } ?: false
    }

    suspend fun extractDescriptorFromJpegBytes(jpegBytes: ByteArray): List<Double>? {
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        return extractDescriptorFromDataUri("data:image/jpeg;base64,$b64")
    }

    suspend fun extractDescriptorFromDataUri(dataUri: String): List<Double>? {
        if (!ensureInitialized()) return null
        val callId = java.util.UUID.randomUUID().toString()
        val deferred = CompletableDeferred<List<Double>?>()
        pendingCalls[callId] = deferred

        withContext(Dispatchers.Main) {
            val wv = webView
            if (wv == null) {
                pendingCalls.remove(callId)?.complete(null)
            } else {
                val qId = JSONObject.quote(callId)
                val qUri = JSONObject.quote(dataUri)
                wv.evaluateJavascript("window.extractFace128($qId, $qUri);", null)
            }
        }
        val out = withTimeoutOrNull(18_000L) { deferred.await() }
        pendingCalls.remove(callId)
        return out
    }

    fun destroy() {
        pendingCalls.values.forEach { it.complete(null) }
        pendingCalls.clear()
        webView?.stopLoading()
        webView?.destroy()
        webView = null
    }

    private companion object {
        val EXTRACTOR_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8"/>
<script src="https://appassets.androidplatform.net/assets/faceapi/face-api.js"></script>
</head>
<body>
<script>
(async function(){
  const MODEL_URL = 'https://appassets.androidplatform.net/assets/faceapi/model';
  let modelsOk = false;
  try {
    await Promise.all([
      faceapi.nets.tinyFaceDetector.loadFromUri(MODEL_URL),
      faceapi.nets.faceLandmark68Net.loadFromUri(MODEL_URL),
      faceapi.nets.faceRecognitionNet.loadFromUri(MODEL_URL)
    ]);
    modelsOk = true;
  } catch (e) {
    modelsOk = false;
  }
  if (window.FaceBridge) window.FaceBridge.onEngineReady(modelsOk);

  window.extractFace128 = async function(callId, dataUri) {
    try {
      if (!modelsOk) { window.FaceBridge.onDescriptorResult(callId, ''); return; }
      const img = new Image();
      await new Promise((res, rej) => {
        img.onload = res;
        img.onerror = rej;
        img.src = dataUri;
      });
      // Pad image by 22% whitespace margin so tight portraits & close selfies both detect cleanly
      const padW = Math.round(img.width * 1.44);
      const padH = Math.round(img.height * 1.44);
      const canvas = document.createElement('canvas');
      canvas.width = Math.max(240, padW);
      canvas.height = Math.max(240, padH);
      const ctx = canvas.getContext('2d');
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.drawImage(img, (canvas.width - img.width) / 2, (canvas.height - img.height) / 2);

      let det = await faceapi.detectSingleFace(
        canvas,
        new faceapi.TinyFaceDetectorOptions({ inputSize: 416, scoreThreshold: 0.25 })
      ).withFaceLandmarks().withFaceDescriptor();

      if (!det) {
        det = await faceapi.detectSingleFace(
          img,
          new faceapi.TinyFaceDetectorOptions({ inputSize: 320, scoreThreshold: 0.18 })
        ).withFaceLandmarks().withFaceDescriptor();
      }
      if (!det || !det.descriptor) {
        window.FaceBridge.onDescriptorResult(callId, '');
        return;
      }
      const arr = Array.from(det.descriptor).map(v => Number(v.toFixed(6)));
      window.FaceBridge.onDescriptorResult(callId, JSON.stringify(arr));
    } catch (e) {
      window.FaceBridge.onDescriptorResult(callId, '');
    }
  };
})();
</script>
</body>
</html>
""".trimIndent()
    }
}
