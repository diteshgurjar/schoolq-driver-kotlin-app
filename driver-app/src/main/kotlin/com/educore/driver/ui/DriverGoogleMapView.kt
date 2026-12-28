package com.educore.driver.ui

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.educore.driver.data.RouteStopItem
import com.educore.driver.data.SchoolCampusInfo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Interactive Leaflet + Google Map Layer for Bus Driver Live Navigation.
 * Features:
 * - Real Google Maps Road (lyrs=m) & Hybrid Satellite (lyrs=y) tiles
 * - Smooth animated custom 2D School Bus SVG icon rotated by real GPS bearing (never fake-moved!)
 * - Color-coded route stops: Green Pickup, Orange Drop, Highlighted Next Stop star, Checked Completed
 * - Real OSRM driving route polyline + fallback dashed stop line
 * - Tapping any stop marker triggers onStopSelected(stopId) via JavascriptInterface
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
    zoomDeltaRequest: Pair<Int, Int>, // (nonce, delta: +1 / -1)
    recenterNonce: Int,
    overviewNonce: Int,
    onStopSelected: (RouteStopItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }

    val stopsById = remember(stops) { stops.associateBy { it.id } }

    fun pushStateToJs(wv: WebView?) {
        if (wv == null || !pageLoaded) return
        val payload = JSONObject().apply {
            put("busLat", busLat ?: JSONObject.NULL)
            put("busLng", busLng ?: JSONObject.NULL)
            put("busNumber", busNumber)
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
                if (st.latitude != null && st.longitude != null) {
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
        }
        val escaped = JSONObject.quote(payload.toString())
        wv.post {
            wv.evaluateJavascript("if(window.updateDriverMap) window.updateDriverMap($escaped);", null)
        }
    }

    LaunchedEffect(
        pageLoaded,
        busLat,
        busLng,
        speedKmh,
        headingDeg,
        isTripActive,
        stops,
        nextStopId,
        routeCoordinates,
        autoFollow,
        isSatellite
    ) {
        pushStateToJs(webViewRef)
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
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    setLayerType(WebView.LAYER_TYPE_HARDWARE, null)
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
                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageLoaded = true
                            pushStateToJs(view)
                        }
                    }
                    loadDataWithBaseURL("https://maps.google.com/", MAP_HTML, "text/html", "UTF-8", null)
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
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body, #map { margin:0; padding:0; width:100%; height:100%; background:#EEF3FA; overflow:hidden; }
  .leaflet-control-attribution { display:none !important; }
  .stop-pin {
    width:28px; height:28px; border-radius:50%; display:flex; align-items:center; justify-content:center;
    color:#fff; font-family:system-ui,-apple-system,sans-serif; font-weight:800; font-size:12px;
    border:2.5px solid #fff; box-shadow:0 3px 8px rgba(15,39,68,0.32);
  }
  .stop-next {
    width:34px; height:34px; background:#1555ED; animation:pulseNext 1.6s infinite;
  }
  @keyframes pulseNext {
    0% { box-shadow:0 0 0 0 rgba(21,85,237,0.55); }
    70% { box-shadow:0 0 0 12px rgba(21,85,237,0); }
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
  const map = L.map('map', { zoomControl: false, attributionControl: false }).setView([27.5535, 76.6345], 14);
  const roadLayer = L.tileLayer('https://mt{s}.google.com/vt/lyrs=m&hl=en&scale=2&x={x}&y={y}&z={z}', { subdomains:'0123', maxZoom:20 }).addTo(map);
  const satLayer = L.tileLayer('https://mt{s}.google.com/vt/lyrs=y&hl=en&scale=2&x={x}&y={y}&z={z}', { subdomains:'0123', maxZoom:20 });

  let isSat = false;
  let autoFollow = true;
  let hasCenteredInitially = false;
  let lastState = null;

  let busMarker = null;
  let currentBusPos = null;
  let animFrame = null;
  let currentHeading = 0;

  let roadPolyline = null;
  let fallbackLine = null;
  let campusMarker = null;
  let stopMarkers = [];

  function busSvgHtml(headingDeg, active) {
    const glow = active ? '#2563EB' : '#64748B';
    return '<div class="bus-wrap" style="transform: rotate(' + headingDeg + 'deg);">' +
      '<svg width="46" height="46" viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg">' +
      '<circle cx="32" cy="32" r="28" fill="' + glow + '" fill-opacity="0.16"/>' +
      '<rect x="19" y="10" width="26" height="44" rx="7" fill="#FBBF24" stroke="#0F2744" stroke-width="2.5"/>' +
      '<rect x="22" y="13" width="20" height="10" rx="3" fill="#0F2744"/>' +
      '<rect x="23" y="14.5" width="18" height="4.5" rx="1.5" fill="#93C5FD"/>' +
      '<rect x="22" y="26" width="20" height="14" rx="2.5" fill="#FEF3C7"/>' +
      '<line x1="25" y1="30" x2="39" y2="30" stroke="#D97706" stroke-width="1.5"/>' +
      '<line x1="25" y1="35" x2="39" y2="35" stroke="#D97706" stroke-width="1.5"/>' +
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
    const dLat = Math.abs(targetLat - start[0]);
    const dLng = Math.abs(targetLng - start[1]);
    busMarker.setIcon(L.divIcon({ className:'', html: busSvgHtml(currentHeading, active), iconSize:[52,52], iconAnchor:[26,26] }));

    if (dLat < 0.000005 && dLng < 0.000005) {
      currentBusPos = [targetLat, targetLng];
      busMarker.setLatLng(currentBusPos);
      return;
    }
    if (animFrame) cancelAnimationFrame(animFrame);
    const startTime = performance.now();
    const duration = 900;
    function step(now) {
      const t = Math.min(1, (now - startTime) / duration);
      const ease = 1 - Math.pow(1 - t, 3);
      const lat = start[0] + (targetLat - start[0]) * ease;
      const lng = start[1] + (targetLng - start[1]) * ease;
      currentBusPos = [lat, lng];
      busMarker.setLatLng(currentBusPos);
      if (t < 1) animFrame = requestAnimationFrame(step);
    }
    animFrame = requestAnimationFrame(step);
  }

  window.updateDriverMap = function(rawJson) {
    const data = JSON.parse(rawJson);
    lastState = data;
    autoFollow = !!data.autoFollow;

    if (data.isSatellite && !isSat) {
      map.removeLayer(roadLayer);
      satLayer.addTo(map);
      isSat = true;
    } else if (!data.isSatellite && isSat) {
      map.removeLayer(satLayer);
      roadLayer.addTo(map);
      isSat = false;
    }

    // Campus marker
    if (data.campusLat && data.campusLng) {
      const cHtml = '<div class="stop-pin" style="background:#0F2744;width:32px;height:32px;">S</div>';
      const cIcon = L.divIcon({ className:'', html:cHtml, iconSize:[32,32], iconAnchor:[16,16] });
      if (!campusMarker) {
        campusMarker = L.marker([data.campusLat, data.campusLng], { icon:cIcon }).addTo(map);
      } else {
        campusMarker.setLatLng([data.campusLat, data.campusLng]);
      }
    }

    // Stops markers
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
      else if ((data.busNumber || '').length > 0 && st.completed === false && data.nextStopId > -1 && st.order > 999) {
        bg = '#EA580C';
      }
      const icon = L.divIcon({
        className:'',
        html:'<div class="' + cls + '" style="background:' + bg + ';">' + label + '</div>',
        iconSize: isNext ? [34,34] : [28,28],
        iconAnchor: isNext ? [17,17] : [14,14]
      });
      const mk = L.marker([st.lat, st.lng], { icon:icon }).addTo(map);
      mk.on('click', () => {
        if (window.AndroidBridge && window.AndroidBridge.onStopClicked) {
          window.AndroidBridge.onStopClicked(st.id);
        }
      });
      stopMarkers.push(mk);
    });
    if (data.campusLat && data.campusLng && fallbackPts.length > 0) {
      fallbackPts.push([data.campusLat, data.campusLng]);
    }

    // Route lines
    if (fallbackLine) { map.removeLayer(fallbackLine); fallbackLine = null; }
    if (roadPolyline) { map.removeLayer(roadPolyline); roadPolyline = null; }

    if (fallbackPts.length >= 2) {
      fallbackLine = L.polyline(fallbackPts, { color:'#93C5FD', weight:4, dashArray:'6,8', opacity:0.75 }).addTo(map);
    }
    if (data.routeCoords && data.routeCoords.length >= 2) {
      roadPolyline = L.polyline(data.routeCoords, { color:'#1555ED', weight:5.5, opacity:0.92 }).addTo(map);
    }

    // Live Bus Position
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

  window.adjustZoom = function(delta) {
    if (delta > 0) map.zoomIn(); else map.zoomOut();
  };

  window.recenterOnBus = function() {
    if (currentBusPos) {
      map.setView(currentBusPos, 16, { animate:true });
    } else {
      window.fitRouteOverview();
    }
  };

  window.fitRouteOverview = function() {
    const pts = [];
    if (currentBusPos) pts.push(currentBusPos);
    stopMarkers.forEach(m => pts.push(m.getLatLng()));
    if (campusMarker) pts.push(campusMarker.getLatLng());
    if (pts.length >= 2) {
      map.fitBounds(L.latLngBounds(pts), { padding:[44, 44], maxZoom:16 });
    } else if (pts.length === 1) {
      map.setView(pts[0], 15);
    }
  };
})();
</script>
</body>
</html>
""".trimIndent()
