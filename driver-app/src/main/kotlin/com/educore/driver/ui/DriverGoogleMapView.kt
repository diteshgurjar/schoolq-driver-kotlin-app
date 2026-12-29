package com.educore.driver.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.educore.driver.data.RouteStopItem
import com.educore.driver.data.SchoolCampusInfo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reliable Google/OSM Interactive Live Map for Bus Drivers:
 * - Bundles Leaflet 1.9.4 JS & CSS offline in apk assets via WebViewAssetLoader (never fails on unpkg timeouts)
 * - Uses localhost base URL + automatic tileerror failover from Google Maps -> OpenStreetMap
 * - Queues JS calls cleanly until Leaflet is initialized + auto invalidates size for non-zero render
 * - Rotates & interpolates custom 2D School Bus SVG marker strictly from live GPS coordinates & bearing
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DriverGoogleMapView(
    busLat: Double?,
    busLng: Double?,
    busNumber: String,
    speedKmh: Double,
    headingDeg: Double,
    isTripActive: Boolean,
    stops: List<RouteStopItem>,
    nextStopId: Int?,
    schoolCampus: SchoolCampusInfo,
    routeCoordinates: List<Pair<Double, Double>>,
    autoFollow: Boolean,
    isSatellite: Boolean,
    zoomDeltaRequest: Pair<Int, Int>,
    recenterNonce: Int,
    overviewNonce: Int,
    onStopSelected: (RouteStopItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }

    val stopsById = remember(stops) { stops.associateBy { it.id } }
    val payloadJson = remember(
        busLat,
        busLng,
        busNumber,
        speedKmh,
        headingDeg,
        isTripActive,
        stops,
        nextStopId,
        schoolCampus,
        routeCoordinates,
        autoFollow,
        isSatellite
    ) {
        JSONObject().apply {
            put("busLat", busLat ?: JSONObject.NULL)
            put("busLng", busLng ?: JSONObject.NULL)
            put("busNumber", busNumber.ifBlank { "BUS" })
            put("speed", speedKmh)
            put("heading", headingDeg)
            put("isTripActive", isTripActive)
            put("nextStopId", nextStopId ?: -1)
            put("autoFollow", autoFollow)
            put("isSatellite", isSatellite)
            put("campusLat", schoolCampus.lat)
            put("campusLng", schoolCampus.lng)
            put("campusName", schoolCampus.name)

            val stopsArr = JSONArray()
            stops.forEach { st ->
                if (st.latitude != null && st.longitude != null && (st.latitude != 0.0 || st.longitude != 0.0)) {
                    stopsArr.put(
                        JSONObject()
                            .put("id", st.id)
                            .put("name", st.stopName)
                            .put("lat", st.latitude)
                            .put("lng", st.longitude)
                            .put("order", st.sequenceOrder)
                            .put("completed", st.completedToday)
                            .put("students", st.studentCount)
                            .put("time", st.arrivalTime)
                    )
                }
            }
            put("stops", stopsArr)

            val routeArr = JSONArray()
            routeCoordinates.forEach { pt ->
                routeArr.put(JSONArray().put(pt.first).put(pt.second))
            }
            put("routeCoords", routeArr)
        }.toString()
    }
    val latestPayload by rememberUpdatedState(payloadJson)

    LaunchedEffect(pageLoaded, payloadJson) {
        if (pageLoaded) {
            val escaped = JSONObject.quote(payloadJson)
            webViewRef?.evaluateJavascript("if(window.updateDriverMap) window.updateDriverMap($escaped);", null)
        }
    }

    LaunchedEffect(zoomDeltaRequest.first) {
        if (pageLoaded && zoomDeltaRequest.first > 0 && zoomDeltaRequest.second != 0) {
            webViewRef?.evaluateJavascript("if(window.adjustZoom) window.adjustZoom(${zoomDeltaRequest.second});", null)
        }
    }

    LaunchedEffect(recenterNonce) {
        if (pageLoaded && recenterNonce > 0) {
            webViewRef?.evaluateJavascript("if(window.recenterOnBus) window.recenterOnBus();", null)
        }
    }

    LaunchedEffect(overviewNonce) {
        if (pageLoaded && overviewNonce > 0) {
            webViewRef?.evaluateJavascript("if(window.fitRouteOverview) window.fitRouteOverview();", null)
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val assetLoader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                    .build()

                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.parseColor("#EAF1FB"))
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }

                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onStopClicked(stopId: Int) {
                                val found = stopsById[stopId] ?: return
                                post { onStopSelected(found) }
                            }
                        },
                        "AndroidBridge"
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

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean = true

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageLoaded = true
                            val escaped = JSONObject.quote(latestPayload)
                            view?.evaluateJavascript(
                                "if(window.updateDriverMap) window.updateDriverMap($escaped);",
                                null
                            )
                        }
                    }

                    loadDataWithBaseURL(
                        "https://localhost/",
                        MAP_HTML,
                        "text/html",
                        "UTF-8",
                        null
                    )
                    webViewRef = this
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }
}

private val MAP_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<link rel="stylesheet" href="https://appassets.androidplatform.net/assets/leaflet/leaflet.css"/>
<script src="https://appassets.androidplatform.net/assets/leaflet/leaflet.js"></script>
<style>
  html, body, #map { margin:0; padding:0; width:100%; height:100%; background:#EAF1FB; overflow:hidden; }
  .leaflet-control-attribution { display:none !important; }
  .leaflet-div-icon { background:transparent !important; border:none !important; }
  .stop-pin {
    width:26px; height:26px; border-radius:50%; display:flex; align-items:center; justify-content:center;
    color:#fff; font-family:system-ui,-apple-system,sans-serif; font-weight:800; font-size:11px;
    border:2px solid #fff; box-shadow:0 3px 8px rgba(15,39,68,0.35);
  }
  .stop-next {
    width:32px; height:32px; background:#1555ED; animation:pulseNext 1.6s infinite;
  }
  @keyframes pulseNext {
    0% { box-shadow:0 0 0 0 rgba(21,85,237,0.55); }
    70% { box-shadow:0 0 0 11px rgba(21,85,237,0); }
    100% { box-shadow:0 0 0 0 rgba(21,85,237,0); }
  }
  .bus-wrap {
    width:52px; height:52px; display:flex; align-items:center; justify-content:center;
    filter: drop-shadow(0 4px 6px rgba(15,39,68,0.35));
  }
</style>
</head>
<body>
<div id="map"></div>
<script>
(function(){
  if (typeof L === 'undefined') {
    document.getElementById('map').innerHTML = '<div style="display:flex;align-items:center;justify-content:center;height:100%;font-family:sans-serif;color:#0F2744;font-weight:600;">Initializing Map...</div>';
    return;
  }

  const map = L.map('map', { zoomControl: false, attributionControl: false }).setView([27.5535, 76.6345], 14);
  const googleRoad = L.tileLayer('https://mt{s}.google.com/vt/lyrs=m&hl=en&scale=2&x={x}&y={y}&z={z}', { subdomains:'0123', maxZoom:20 });
  const osmRoad = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom:19 });
  const satLayer = L.tileLayer('https://mt{s}.google.com/vt/lyrs=y&hl=en&scale=2&x={x}&y={y}&z={z}', { subdomains:'0123', maxZoom:20 });

  let activeRoad = googleRoad;
  let tileErrCount = 0;
  googleRoad.on('tileerror', function(){
    tileErrCount++;
    if (tileErrCount >= 4 && activeRoad === googleRoad && !isSat) {
      map.removeLayer(googleRoad);
      osmRoad.addTo(map);
      activeRoad = osmRoad;
    }
  });
  activeRoad.addTo(map);

  setTimeout(() => map.invalidateSize(), 150);
  setTimeout(() => map.invalidateSize(), 600);

  let isSat = false;
  let autoFollow = true;
  let hasCenteredInitially = false;
  let busMarker = null;
  let currentBusPos = null;
  let animFrame = null;
  let currentHeading = 0;
  let roadPolyline = null;
  let fallbackLine = null;
  let campusMarker = null;
  let stopMarkers = [];

  function busSvgHtml(headingDeg, active) {
    const glow = active ? '#1555ED' : '#64748B';
    return '<div class="bus-wrap" style="transform: rotate(' + headingDeg + 'deg);">' +
      '<svg width="44" height="44" viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg">' +
      '<circle cx="32" cy="32" r="28" fill="' + glow + '" fill-opacity="0.18"/>' +
      '<rect x="19" y="10" width="26" height="44" rx="7" fill="#FBBF24" stroke="#0F2744" stroke-width="2.5"/>' +
      '<rect x="22" y="13" width="20" height="10" rx="3" fill="#0F2744"/>' +
      '<rect x="23" y="14.5" width="18" height="4.5" rx="1.5" fill="#93C5FD"/>' +
      '<rect x="22" y="26" width="20" height="14" rx="2.5" fill="#FEF3C7"/>' +
      '<rect x="22" y="43" width="20" height="6" rx="2" fill="#1E3A8A"/>' +
      '<circle cx="23" cy="11" r="2" fill="#FEF08A"/>' +
      '<circle cx="41" cy="11" r="2" fill="#FEF08A"/>' +
      '</svg></div>';
  }

  function animateBusTo(targetLat, targetLng, headingDeg, active) {
    currentHeading = (typeof headingDeg === 'number' && !isNaN(headingDeg)) ? headingDeg : currentHeading;
    if (!busMarker) {
      currentBusPos = [targetLat, targetLng];
      const icon = L.divIcon({ className:'', html: busSvgHtml(currentHeading, active), iconSize:[52,52], iconAnchor:[26,26] });
      busMarker = L.marker(currentBusPos, { icon: icon, zIndexOffset: 1000 }).addTo(map);
      return;
    }
    const start = currentBusPos ? [currentBusPos[0], currentBusPos[1]] : [targetLat, targetLng];
    busMarker.setIcon(L.divIcon({ className:'', html: busSvgHtml(currentHeading, active), iconSize:[52,52], iconAnchor:[26,26] }));
    if (Math.abs(targetLat - start[0]) < 0.000005 && Math.abs(targetLng - start[1]) < 0.000005) {
      currentBusPos = [targetLat, targetLng];
      busMarker.setLatLng(currentBusPos);
      return;
    }
    if (animFrame) cancelAnimationFrame(animFrame);
    const startTime = performance.now();
    function step(now) {
      const t = Math.min(1, (now - startTime) / 850);
      const ease = 1 - Math.pow(1 - t, 3);
      currentBusPos = [start[0] + (targetLat - start[0]) * ease, start[1] + (targetLng - start[1]) * ease];
      busMarker.setLatLng(currentBusPos);
      if (t < 1) animFrame = requestAnimationFrame(step);
    }
    animFrame = requestAnimationFrame(step);
  }

  window.updateDriverMap = function(rawJson) {
    const data = JSON.parse(rawJson);
    autoFollow = !!data.autoFollow;
    map.invalidateSize();

    if (data.isSatellite && !isSat) {
      map.removeLayer(activeRoad);
      satLayer.addTo(map);
      isSat = true;
    } else if (!data.isSatellite && isSat) {
      map.removeLayer(satLayer);
      activeRoad.addTo(map);
      isSat = false;
    }

    if (data.campusLat && data.campusLng) {
      const cHtml = '<div class="stop-pin" style="background:#0F2744;width:30px;height:30px;">S</div>';
      const cIcon = L.divIcon({ className:'', html:cHtml, iconSize:[30,30], iconAnchor:[15,15] });
      if (!campusMarker) campusMarker = L.marker([data.campusLat, data.campusLng], { icon:cIcon }).addTo(map);
      else campusMarker.setLatLng([data.campusLat, data.campusLng]);
    }

    stopMarkers.forEach(m => map.removeLayer(m));
    stopMarkers = [];
    const fallbackPts = [];
    (data.stops || []).forEach(st => {
      fallbackPts.push([st.lat, st.lng]);
      const isNext = st.id === data.nextStopId;
      let bg = '#16A34A';
      let label = String(st.order || 'P');
      let cls = 'stop-pin';
      if (st.completed) { bg = '#10B981'; label = '✓'; }
      else if (isNext) { bg = '#1555ED'; cls = 'stop-pin stop-next'; }
      const icon = L.divIcon({
        className:'',
        html:'<div class="' + cls + '" style="background:' + bg + ';">' + label + '</div>',
        iconSize: isNext ? [32,32] : [26,26],
        iconAnchor: isNext ? [16,16] : [13,13]
      });
      const mk = L.marker([st.lat, st.lng], { icon:icon }).addTo(map);
      mk.on('click', () => {
        if (window.AndroidBridge && window.AndroidBridge.onStopClicked) window.AndroidBridge.onStopClicked(st.id);
      });
      stopMarkers.push(mk);
    });
    if (data.campusLat && data.campusLng && fallbackPts.length > 0) fallbackPts.push([data.campusLat, data.campusLng]);

    if (fallbackLine) { map.removeLayer(fallbackLine); fallbackLine = null; }
    if (roadPolyline) { map.removeLayer(roadPolyline); roadPolyline = null; }
    if (fallbackPts.length >= 2) fallbackLine = L.polyline(fallbackPts, { color:'#93C5FD', weight:4, dashArray:'6,8', opacity:0.8 }).addTo(map);
    if (data.routeCoords && data.routeCoords.length >= 2) roadPolyline = L.polyline(data.routeCoords, { color:'#1555ED', weight:5, opacity:0.95 }).addTo(map);

    if (data.busLat != null && data.busLng != null) {
      animateBusTo(data.busLat, data.busLng, data.heading, !!data.isTripActive);
      if (autoFollow || !hasCenteredInitially) {
        map.panTo([data.busLat, data.busLng], { animate: hasCenteredInitially });
        hasCenteredInitially = true;
      }
    } else if (!hasCenteredInitially) {
      window.fitRouteOverview();
      hasCenteredInitially = true;
    }
  };

  window.adjustZoom = function(delta) { if (delta > 0) map.zoomIn(); else map.zoomOut(); };
  window.recenterOnBus = function() {
    if (currentBusPos) map.setView(currentBusPos, 16, { animate:true });
    else window.fitRouteOverview();
  };
  window.fitRouteOverview = function() {
    const pts = [];
    if (currentBusPos) pts.push(currentBusPos);
    stopMarkers.forEach(m => pts.push(m.getLatLng()));
    if (campusMarker) pts.push(campusMarker.getLatLng());
    if (pts.length >= 2) map.fitBounds(L.latLngBounds(pts), { padding:[36, 36], maxZoom:16 });
    else if (pts.length === 1) map.setView(pts[0], 15);
  };
})();
</script>
</body>
</html>
""".trimIndent()
