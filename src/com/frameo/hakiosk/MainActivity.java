package com.frameo.hakiosk;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.util.Log;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Calendar;

public class MainActivity extends Activity implements MiniServer.Callback {
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final String JS_DETECT_BG =
            "(function(){try{"
            + "function valid(c){return c && c!=='rgba(0, 0, 0, 0)' && c!=='transparent';}"
            + "function bgOf(n){if(!n)return '';try{var c=getComputedStyle(n).backgroundColor;return valid(c)?c:'';}catch(e){return '';}}"
            + "var ha=document.querySelector('home-assistant');"
            + "if(ha&&ha.shadowRoot){var main=ha.shadowRoot.querySelector('home-assistant-main');"
            + "if(main&&main.shadowRoot){var pp=main.shadowRoot.querySelector('partial-panel-resolver');"
            + "if(pp){var panel=pp.querySelector('ha-panel-lovelace, ha-panel-home');"
            + "if(panel&&panel.shadowRoot){var hui=panel.shadowRoot.querySelector('hui-root');"
            + "if(hui&&hui.shadowRoot){var pv=hui.shadowRoot.querySelector('hui-panel-view');"
            + "if(pv&&pv.shadowRoot){var card=pv.shadowRoot.querySelector('tablet-dashboard-card');"
            + "if(card&&card.shadowRoot){var els=card.shadowRoot.querySelectorAll('*');"
            + "for(var i=0;i<els.length;i++){var el=els[i];var r=el.getBoundingClientRect?el.getBoundingClientRect():null;"
            + "if(r&&r.width>1000&&r.height>500){var c=bgOf(el);if(c)return c;}}}}}}}}}"
            + "var nodes=[ha,document.body,document.documentElement];"
            + "for(var j=0;j<nodes.length;j++){var n=nodes[j];if(!n)continue;"
            + "var v=getComputedStyle(n).getPropertyValue('--ha-app-background');"
            + "if(v&&v.trim())return v.trim();"
            + "var bg=getComputedStyle(n).backgroundColor;if(valid(bg))return bg;}"
            + "return '';}catch(e){return '';}})()";
    static final String JS_KIOSK_BODY =
            "function adStyle(root,css,id){if(!root||!css)return;"
            + "var ex=null;try{ex=root.querySelector('#'+id);}catch(e){}"
            + "if(!ex){ex=document.createElement('style');ex.id=id;try{(root.head||root).appendChild(ex);}catch(e){return;}}"
            + "if(ex.textContent!==css)ex.textContent=css;}"
            + "var GLOBAL_CSS='::-webkit-scrollbar{display:none !important;width:0 !important;height:0 !important;}';"
            + "if(CENTER&&TEXT_SCALE!==100){GLOBAL_CSS+='html{font-size:'+(14*TEXT_SCALE/100)+'px !important;}';}"
            + "if(HIDE){GLOBAL_CSS+='*{--ha-sidebar-width:0px !important;--mdc-drawer-width:0px !important;}';"
            + "GLOBAL_CSS+=':root,html,body,home-assistant{--ha-sidebar-width:0px !important;--mdc-drawer-width:0px !important;}';}"
            + "var SIDEBAR_CSS=':host{--ha-sidebar-width:0px !important;--mdc-drawer-width:0px !important;width:100% !important;}';"
            + "SIDEBAR_CSS+='.sidebar-shell{display:none !important;width:0 !important;border-inline-end:none !important;}';"
            + "SIDEBAR_CSS+='wa-drawer{display:none !important;}';"
            + "SIDEBAR_CSS+='.app-content{padding-inline-start:0 !important;width:100% !important;}';"
            + "SIDEBAR_CSS+='#drawer{display:none !important;width:0 !important;visibility:hidden !important;}';"
            + "SIDEBAR_CSS+='.mdc-drawer{display:none !important;width:0 !important;}';"
            + "SIDEBAR_CSS+='aside{display:none !important;}';"
            + "SIDEBAR_CSS+='.mdc-drawer-app-content{margin-left:0 !important;width:100% !important;}';"
            + "var CARD_CSS='.card{border-radius:0 !important;}[data-field=\"self-use\"],[data-field=\"self-use-flow\"]{display:none !important;}span:has(>[data-field=\"self-use-flow\"]){display:none !important;}[data-field=\"free-body\"] .fp-section:nth-of-type(4){display:none !important;}[data-field=\"free-body\"] .fp-section:nth-of-type(3){display:none !important;}';"
            + "if(CENTER){CARD_CSS+='.card{width:100% !important;margin:0 !important;padding:8px !important;gap:8px !important;height:auto !important;}.grid{gap:8px !important;grid-template-rows:auto auto !important;grid-template-columns:1.02fr 0.95fr 1.05fr !important;grid-template-areas:\"hero zappi free\" \"daily daily daily\" !important;}.panel{padding:14px 16px !important;}.metric{padding:6px 0 !important;}.panel h3{margin-bottom:8px !important;}.rows{gap:5px 12px !important;}.free{display:flex !important;flex-direction:column !important;justify-content:center !important;}.battery-status .value{font-size:2.9rem !important;margin-top:4px !important;}.battery-status{flex-wrap:wrap !important;border-top:none !important;padding-top:0 !important;margin-top:0 !important;}.hero-values .metric:nth-child(3){display:flex !important;align-items:baseline !important;flex-wrap:wrap !important;column-gap:18px !important;grid-column:1/-1 !important;order:4 !important;}.hero-values .metric:nth-child(3) .label{order:0 !important;flex:1 1 100% !important;}.hero-values .metric:nth-child(3) .battery-status{order:1 !important;display:flex !important;flex-direction:column !important;align-items:flex-start !important;gap:0px !important;flex:1 1 calc(50% - 9px) !important;}.hero-values .metric:nth-child(3)>.value{order:2 !important;margin-left:0 !important;flex:1 1 calc(50% - 9px) !important;flex-shrink:0 !important;min-width:max-content !important;}.metric:has(.battery-status){display:flex !important;align-items:baseline !important;flex-wrap:wrap !important;column-gap:18px !important;grid-column:1/-1 !important;order:4 !important;}.metric:has(.battery-status) .label{order:0 !important;flex:1 1 100% !important;}.metric:has(.battery-status) .battery-status{order:1 !important;display:flex !important;flex-direction:column !important;align-items:flex-start !important;gap:0px !important;flex:1 1 calc(50% - 9px) !important;}.metric:has(.battery-status)>.value{order:2 !important;margin-left:0 !important;flex:1 1 calc(50% - 9px) !important;flex-shrink:0 !important;min-width:max-content !important;}.soc.idle,.soc.unknown{color:#ffffff !important;}.metric .label,.day-stat .label{font-size:1rem !important;}.panel h3,.fp-section h4{font-size:1rem !important;}.metric .sub{font-size:1.05rem !important;}.battery-dir{font-size:1.05rem !important;margin-top:4px !important;}';}"
            + "var HEADER_CSS='';"
            + "if(HIDE){HEADER_CSS+='#view{min-height:100vh !important;padding-top:0 !important;--header-height:0 !important;}';"
            + "HEADER_CSS+='app-header{display:none !important;height:0 !important;visibility:hidden !important;}';"
            + "HEADER_CSS+='.header{display:none !important;}app-toolbar{display:none !important;}';"
            + "HEADER_CSS+='ha-menu-button{display:none !important;}ha-button-menu{display:none !important;}';}"
            + "HEADER_CSS+='*{border-radius:0 !important;}';"
            + "if(CENTER){HEADER_CSS+='#view{display:flex !important;flex-direction:column !important;justify-content:center !important;min-height:100% !important;}';}"
            + "function applyKiosk(){try{"
            + "adStyle(document.head,GLOBAL_CSS,'ha-kiosk-global');"
            + "var ha=document.querySelector('home-assistant');if(!ha||!ha.shadowRoot)return;"
            + "var main=ha.shadowRoot.querySelector('home-assistant-main');if(!main)return;"
            + "if(HIDE){try{if(main.style.getPropertyValue('--ha-sidebar-width')!=='0px')main.style.setProperty('--ha-sidebar-width','0px','important');}catch(e){}}"
            + "if(!main.shadowRoot)return;"
            + "if(HIDE){var drawer=main.shadowRoot.querySelector('ha-drawer');"
            + "if(drawer&&drawer.shadowRoot)adStyle(drawer.shadowRoot,SIDEBAR_CSS,'ha-kiosk-sidebar');}"
            + "var pp=main.shadowRoot.querySelector('partial-panel-resolver');if(!pp)return;"
            + "var panel=pp.querySelector('ha-panel-lovelace, ha-panel-home');if(!panel||!panel.shadowRoot)return;"
            + "var hui=panel.shadowRoot.querySelector('hui-root');if(!hui||!hui.shadowRoot)return;"
            + "if(HEADER_CSS)adStyle(hui.shadowRoot,HEADER_CSS,'ha-kiosk-header');"
            + "if(CENTER){try{var viewEl=hui.shadowRoot.querySelector('#view');"
            + "if(viewEl){var hrefNow=location.href;"
            + "var needFit=(window.__haKioskFitFor!==hui)||(window.__haKioskFitHref!==hrefNow)||(Date.now()-(window.__haKioskFitAt||0)>30000);"
            + "if(needFit||viewEl.scrollHeight>window.innerHeight+10){window.__haKioskFitFor=hui;window.__haKioskFitHref=hrefNow;window.__haKioskFitAt=Date.now();"
            + "document.documentElement.style.zoom='';"
            + "var ch=0;try{var pvF=hui.shadowRoot.querySelector('hui-panel-view');var cardF=pvF&&pvF.shadowRoot?pvF.shadowRoot.querySelector('tablet-dashboard-card'):null;var cardElF=cardF&&cardF.shadowRoot?cardF.shadowRoot.querySelector('.card'):null;if(cardElF)ch=cardElF.offsetHeight;}catch(e){}if(!ch)ch=viewEl.scrollHeight||viewEl.offsetHeight||0;var vh=window.innerHeight||0;"
            + "var s=1;if(ch>vh&&vh>0)s=vh/ch;if(s<0.5)s=0.5;if(s>1)s=1;"
            + "document.documentElement.style.zoom=String(s);"
            + "try{var vhC=(window.innerHeight||0)/s;var pvC=hui.shadowRoot.querySelector('hui-panel-view');var cardC=pvC&&pvC.shadowRoot?pvC.shadowRoot.querySelector('tablet-dashboard-card'):null;var cardElC=cardC&&cardC.shadowRoot?cardC.shadowRoot.querySelector('.card'):null;if(cardElC&&vhC>0){var crC=cardElC.getBoundingClientRect();var wantC=(vhC-crC.height)/2;var deltaC=wantC-crC.y;var curC=parseFloat(viewEl.style.paddingTop||'0')||0;var npC=curC+deltaC;if(npC<0)npC=0;viewEl.style.setProperty('padding-top',npC+'px','important');}}catch(e){}"
            + "var cands=[viewEl,hui.shadowRoot.querySelector('hui-view'),hui.shadowRoot.querySelector('hui-sections-view')];"
            + "for(var ci=0;ci<cands.length;ci++){var pbg='';try{pbg=cands[ci]?getComputedStyle(cands[ci]).backgroundColor:'';}catch(e){}"
            + "if(pbg&&pbg!=='rgba(0, 0, 0, 0)'&&pbg!=='transparent'){document.documentElement.style.setProperty('--ha-app-background',pbg,'important');break;}}"
            + "}"
            + "var pbg2='';try{var pv2=hui.shadowRoot.querySelector('hui-panel-view');var card2=pv2&&pv2.shadowRoot?pv2.shadowRoot.querySelector('tablet-dashboard-card'):null;if(card2&&card2.shadowRoot){adStyle(card2.shadowRoot,CARD_CSS,'ha-kiosk-card');try{var stEl=card2.shadowRoot.querySelector('[data-field=\"solar-today\"]');if(stEl&&stEl.parentElement){var subEl=stEl.parentElement;for(var ti=subEl.childNodes.length-1;ti>=0;ti--){var tn=subEl.childNodes[ti];if(tn.nodeType===3&&tn.textContent.indexOf('Self use')>=0){var headTxt=tn.textContent.slice(0,tn.textContent.indexOf('Self use'));while(headTxt.length&&(headTxt.charCodeAt(headTxt.length-1)===32||headTxt.charCodeAt(headTxt.length-1)===183))headTxt=headTxt.slice(0,-1);tn.textContent=headTxt;}}}}catch(e){}try{var syncFreeRowsC=function(){try{var fbC=card2.shadowRoot.querySelector('[data-field=\"free-body\"]');if(!fbC)return;var mainRowsC=fbC.querySelector('.rows');if(!mainRowsC)return;var labelsC=['Boost active','Battery feasible','Battery needed'];for(var liC=0;liC<labelsC.length;liC++){var labC=labelsC[liC];var hasC=false;var mkC=mainRowsC.querySelectorAll('.k');for(var miC=0;miC<mkC.length;miC++){if(mkC[miC].textContent.indexOf(labC)>=0)hasC=true;}if(hasC)continue;var secsC=fbC.querySelectorAll('.fp-section');for(var siC=0;siC<secsC.length;siC++){var rowsC=secsC[siC].querySelector('.rows');if(!rowsC)continue;var ksC=rowsC.querySelectorAll('.k');var doneC=false;for(var kiC=0;kiC<ksC.length;kiC++){if(ksC[kiC].textContent.indexOf(labC)>=0){var vvC=ksC[kiC].nextElementSibling;mainRowsC.appendChild(ksC[kiC]);if(vvC)mainRowsC.appendChild(vvC);doneC=true;break;}}if(doneC)break;}}}catch(e){}};var syncPillC=function(){try{var pillC=card2.shadowRoot.querySelector('[data-field=\"pill\"]');if(!pillC)return;var fbP=card2.shadowRoot.querySelector('[data-field=\"free-body\"]');if(!fbP)return;var stTxtP='';var ksP=fbP.querySelectorAll('.k');for(var iP=0;iP<ksP.length;iP++){if(ksP[iP].textContent.trim()==='Status'&&ksP[iP].nextElementSibling){stTxtP=ksP[iP].nextElementSibling.textContent;break;}}if(stTxtP.indexOf('Waiting')>=0||stTxtP.indexOf('outside')>=0){if(pillC.textContent.indexOf('Free Power')>=0)pillC.textContent='Live';pillC.classList.remove('active');pillC.classList.add('live');}}catch(e){}};syncFreeRowsC();syncPillC();if(!card2.__haKioskBoostObs){try{card2.__haKioskBoostObs=new MutationObserver(function(){syncFreeRowsC();syncPillC();});card2.__haKioskBoostObs.observe(card2.shadowRoot,{childList:true,subtree:true});}catch(e){}}}catch(e){}var els2=card2.shadowRoot.querySelectorAll('*');for(var cj=0;cj<els2.length;cj++){var el2=els2[cj];var r2=el2.getBoundingClientRect?el2.getBoundingClientRect():null;if(r2&&r2.width>1000&&r2.height>500){var cb2=getComputedStyle(el2).backgroundColor;if(cb2&&cb2!=='rgba(0, 0, 0, 0)'&&cb2!=='transparent'){pbg2=cb2;break;}}}}}catch(e){}"
            + "if(pbg2){document.documentElement.style.setProperty('--ha-app-background',pbg2,'important');try{ha.style.setProperty('--ha-app-background',pbg2,'important');ha.style.setProperty('--primary-background-color',pbg2,'important');document.documentElement.style.setProperty('--primary-background-color',pbg2,'important');document.body.style.setProperty('background',pbg2,'important');document.documentElement.style.setProperty('background',pbg2,'important');}catch(e){}try{if(window.HaKioskBridge)window.HaKioskBridge.setBackground(pbg2);}catch(e){}}"
            + "}}catch(e){}}"
            + "}catch(e){}}"
            + "applyKiosk();"
            + "if(window.__haKioskTimer)clearInterval(window.__haKioskTimer);"
            + "window.__haKioskTimer=setInterval(applyKiosk,2000);";

    private WebView webView;
    private FrameLayout root;
    private TextView errorView;
    private View overlayView;
    private long pendingDownloadId = -1L;
    private final BroadcastReceiver installResultReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int status = intent.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS,
                    android.content.pm.PackageInstaller.STATUS_FAILURE);
            String msg = intent.getStringExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE);
            StringBuilder keysSb = new StringBuilder();
            if (intent.getExtras() != null) {
                for (String k : intent.getExtras().keySet()) keysSb.append(k).append(',');
            }
            Log.d("HaKioskUpdate", "install result status=" + status + " msg=" + msg
                    + " keys=" + keysSb);
            if (status == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION) {
                // PackageInstaller.EXTRA_INTENT is hidden in the compile stub; literal key:
                Intent confirm = intent.getParcelableExtra("android.intent.extra.INTENT");
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(confirm);
                        Log.d("HaKioskUpdate", "launched install confirmation");
                    } catch (Exception e) {
                        Log.d("HaKioskUpdate", "confirm launch failed: " + e.getMessage());
                    }
                }
            }
        }
    };
    private int downloadPollAttempts = 0;
    private final Runnable downloadPollRunnable = new Runnable() {
        @Override public void run() {
            if (pendingDownloadId < 0) return;
            try {
                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                Cursor c = dm.query(new DownloadManager.Query().setFilterById(pendingDownloadId));
                if (downloadPollAttempts < 4) {
                    Log.d("HaKioskUpdate", "poll attempt=" + downloadPollAttempts
                            + " id=" + pendingDownloadId + " rows=" + (c != null ? c.getCount() : -1));
                }
                if (c != null && c.moveToFirst()) {
                    int idx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int status = idx >= 0 ? c.getInt(idx) : -1;
                    if (downloadPollAttempts < 4) {
                        Log.d("HaKioskUpdate", "poll status=" + status);
                    }
                    c.close();
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        pendingDownloadId = -1L;
                        java.io.File f = UpdateChecker.downloadedFile(MainActivity.this);
                        Log.d("HaKioskUpdate", "download complete, file=" + f
                                + " exists=" + (f != null && f.exists()));
                        if (f != null && f.exists()) {
                            try {
                                UpdateChecker.installApk(MainActivity.this, f);
                                Log.d("HaKioskUpdate", "install intent started");
                            } catch (Exception e) {
                                Log.d("HaKioskUpdate", "install intent failed: " + e.getMessage());
                            }
                        }
                        return;
                    }
                    if (status == DownloadManager.STATUS_FAILED) {
                        Log.d("HaKioskUpdate", "download FAILED");
                        pendingDownloadId = -1L;
                        return;
                    }
                } else if (c != null) {
                    c.close();
                }
            } catch (Exception e) {
                Log.d("HaKioskUpdate", "poll attempt=" + downloadPollAttempts + " failed: " + e.getMessage());
            }
            if (++downloadPollAttempts < 45) {
                handler.postDelayed(this, 2000);
            } else {
                pendingDownloadId = -1L;
            }
        }
    };
    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
            Log.d("HaKioskUpdate", "broadcast received id=" + id + " pending=" + pendingDownloadId);
            if (id < 0 || id != pendingDownloadId) return;
            pendingDownloadId = -1L;
            try {
                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                Cursor c = dm.query(new DownloadManager.Query().setFilterById(id));
                if (c != null && c.moveToFirst()) {
                    int idx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int status = idx >= 0 ? c.getInt(idx) : -1;
                    c.close();
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        java.io.File f = UpdateChecker.downloadedFile(MainActivity.this);
                        if (f != null && f.exists()) UpdateChecker.installApk(MainActivity.this, f);
                    }
                }
            } catch (Exception e) {
                Log.d("HaKioskUpdate", "receiver failed: " + e.getMessage());
            }
        }
    };
    private MiniServer miniServer;
    private float appliedBrightness = -1f;
    private long lastTouchUptime = 0;
    private SharedPreferences prefs;
    private String currentUrl;
    private String loadedUrl = "";
    private boolean nativeLaunched = false;
    private boolean nativeWasShowing = false;
    private boolean showSetupPage = false;
    private boolean waitingForNetwork = false;
    private ConnectivityManager.NetworkCallback networkCallback;
    // (ConnectivityManager.NetworkCallback is a nested type)

    private final Runnable networkTimeoutRunnable = new Runnable() {
        @Override public void run() {
            if (waitingForNetwork) {
                waitingForNetwork = false;
                unregisterNetworkCallbackOnce();
                Log.d("HaKiosk", "network wait timeout, loading anyway (retry loop will take over)");
                loadDashboardNow();
            }
        }
    };

    private boolean isNetworkConnected() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkInfo info = cm != null ? cm.getActiveNetworkInfo() : null;
            return info != null && info.isConnectedOrConnecting();
        } catch (Exception e) {
            return true; // fail open: let the load/retry logic handle errors
        }
    }

    private void loadDashboardNow() {
        String eu = effectiveUrl();
        if (webView != null && eu != null && !eu.isEmpty()) webView.loadUrl(eu);
    }

    private void unregisterNetworkCallbackOnce() {
        handler.removeCallbacks(networkTimeoutRunnable);
        if (networkCallback != null) {
            try {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                if (cm != null) cm.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
            networkCallback = null;
        }
    }

    private void registerNetworkCallbackOnce() {
        if (networkCallback != null) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) {
                loadDashboardNow();
                return;
            }
            NetworkRequest req = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                    .build();
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (!waitingForNetwork) return;
                            waitingForNetwork = false;
                            unregisterNetworkCallbackOnce();
                            Log.d("HaKiosk", "network available, loading dashboard");
                            loadDashboardNow();
                        }
                    });
                }
            };
            cm.registerNetworkCallback(req, networkCallback);
            handler.postDelayed(networkTimeoutRunnable, 15000);
        } catch (Exception e) {
            Log.d("HaKiosk", "network callback unavailable, loading anyway: " + e.getMessage());
            waitingForNetwork = false;
            loadDashboardNow();
        }
    }
    private boolean loadFailed = false;
    private boolean loadErrorThisLoad = false;
    private boolean reloadScheduled = false;
    private int loginRetryCount = 0;
    private long lastLoginRetryAt = 0;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> fileCallback;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable retryRunnable = new Runnable() {
        @Override public void run() {
            if (loadFailed && currentUrl != null && webView != null) {
                webView.loadUrl(effectiveUrl());
            }
        }
    };
    private final Runnable periodicReloadRunnable = new Runnable() {
        @Override public void run() {
            reloadScheduled = false;
            if (currentUrl != null && webView != null && !loadFailed) {
                webView.reload();
            }
            schedulePeriodicReload();
        }
    };

    private final Runnable dimCheckRunnable = new Runnable() {
        @Override public void run() {
            evaluateDim();
            handler.postDelayed(this, 30000);
        }
    };
    private final Runnable redimRunnable = new Runnable() {
        @Override public void run() {
            evaluateDim();
        }
    };

    private boolean isInDimWindow(long nowMs) {
        Integer start = SettingsActivity.parseTimeMinutes(
                prefs.getString(SettingsActivity.KEY_DIM_START, "22:00"));
        Integer end = SettingsActivity.parseTimeMinutes(
                prefs.getString(SettingsActivity.KEY_DIM_END, "07:00"));
        if (start == null) start = 22 * 60;
        if (end == null) end = 7 * 60;
        if (start.equals(end)) return false;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        if (start < end) {
            return nowMin >= start && nowMin < end;
        }
        return nowMin >= start || nowMin < end;
    }

    private boolean isTemporarilyAwake() {
        if (lastTouchUptime <= 0) return false;
        int awakeSeconds = prefs.getInt(SettingsActivity.KEY_AWAKE_SECONDS, 30);
        return SystemClock.uptimeMillis() - lastTouchUptime < awakeSeconds * 1000L;
    }

    private boolean isDimmedNow() {
        return prefs.getBoolean(SettingsActivity.KEY_DIM_ENABLED, true)
                && isInDimWindow(System.currentTimeMillis())
                && !isTemporarilyAwake();
    }

    private void applyBrightness(float brightness) {
        if (appliedBrightness == brightness) return;
        appliedBrightness = brightness;
        // NOTE: this panel ignores both window and system brightness, so
        // dimming uses a translucent black overlay instead (works
        // everywhere; alpha = 100% - dim pct).
        if (overlayView != null) {
            if (brightness >= 0f) {
                int alpha = Math.round((1f - brightness) * 255f);
                if (alpha < 0) alpha = 0;
                if (alpha > 255) alpha = 255;
                overlayView.setBackgroundColor(Color.argb(alpha, 0, 0, 0));
                overlayView.setVisibility(View.VISIBLE);
            } else {
                overlayView.setVisibility(View.GONE);
            }
        }
    }

    private void evaluateDim() {
        if (!prefs.getBoolean(SettingsActivity.KEY_DIM_ENABLED, true)) {
            applyBrightness(-1f);
            return;
        }
        if (isDimmedNow()) {
            int pct = prefs.getInt(SettingsActivity.KEY_DIM_PCT, 20);
            float b = pct / 100f;
            if (b < 0.01f) b = 0.01f;
            if (b > 0.99f) b = 0.99f;
            applyBrightness(b);
        } else {
            applyBrightness(-1f);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            lastTouchUptime = SystemClock.uptimeMillis();
            evaluateDim();
            handler.removeCallbacks(redimRunnable);
            int awakeSeconds = prefs.getInt(SettingsActivity.KEY_AWAKE_SECONDS, 30);
            handler.postDelayed(redimRunnable, awakeSeconds * 1000L);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public JSONObject getSettings() {
        JSONObject o = new JSONObject();
        try {
            o.put("url", prefs.getString(SettingsActivity.KEY_URL, ""));
            o.put("bg_mode", prefs.getString(SettingsActivity.KEY_BG_MODE, SettingsActivity.BG_AUTO));
            o.put("bg_hex", prefs.getString(SettingsActivity.KEY_BG_HEX, "#282A28"));
            o.put("bg_detected", prefs.getString(SettingsActivity.KEY_BG_DETECTED, ""));
            o.put("keep_screen_on", prefs.getBoolean(SettingsActivity.KEY_KEEP_SCREEN_ON, true));
            o.put("hide_menus", prefs.getBoolean(SettingsActivity.KEY_HIDE_MENUS, true));
            o.put("center_content", prefs.getBoolean(SettingsActivity.KEY_CENTER, true));
            o.put("allow_media", prefs.getBoolean(SettingsActivity.KEY_ALLOW_MEDIA, false));
            o.put("debug_webview", prefs.getBoolean(SettingsActivity.KEY_DEBUG, false));
            o.put("reload_minutes", prefs.getInt(SettingsActivity.KEY_RELOAD_MINUTES, 0));
            o.put("text_scale", prefs.getInt(SettingsActivity.KEY_TEXT_SCALE, 140));
            o.put("dim_enabled", prefs.getBoolean(SettingsActivity.KEY_DIM_ENABLED, true));
            o.put("dim_start", prefs.getString(SettingsActivity.KEY_DIM_START, "22:00"));
            o.put("dim_end", prefs.getString(SettingsActivity.KEY_DIM_END, "07:00"));
            o.put("dim_pct", prefs.getInt(SettingsActivity.KEY_DIM_PCT, 20));
            o.put("awake_seconds", prefs.getInt(SettingsActivity.KEY_AWAKE_SECONDS, 30));
            o.put("api_token", prefs.getString(SettingsActivity.KEY_API_TOKEN, ""));
            o.put("cam_mode", prefs.getString(SettingsActivity.KEY_CAM_MODE, SettingsActivity.CAM_MODE_OFF));
            o.put("frigate_url", prefs.getString(SettingsActivity.KEY_FRIGATE_URL, ""));
            o.put("cameras", prefs.getString(SettingsActivity.KEY_CAMERAS, ""));
            o.put("cache_mode", prefs.getString(SettingsActivity.KEY_CACHE_MODE, SettingsActivity.CACHE_DEFAULT));
            o.put("api_enabled", prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true));
            String cj = prefs.getString(SettingsActivity.KEY_CUSTOM_JS, "");
            o.put("custom_js", (cj == null || cj.trim().isEmpty()) ? JS_KIOSK_BODY : cj);
        } catch (Exception ignored) {
        }
        return o;
    }

    private void applyApiEnabled() {
        boolean on = prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true);
        if (on) {
            if (miniServer == null) miniServer = new MiniServer(this);
            miniServer.start();
        } else if (miniServer != null) {
            // Delay slightly so an in-flight settings response can flush
            // before the listening socket closes.
            final MiniServer server = miniServer;
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    server.stop();
                }
            }, 500);
        }
    }

    @Override
    public String getApiToken() {
        return prefs.getString(SettingsActivity.KEY_API_TOKEN, "");
    }

    @Override
    public boolean updateSettings(final JSONObject patch) {
        if (patch == null) return false;
        Integer startMin = null;
        Integer endMin = null;
        if (patch.has("dim_start")) {
            startMin = SettingsActivity.parseTimeMinutes(patch.optString("dim_start"));
            if (startMin == null) return false;
        }
        if (patch.has("dim_end")) {
            endMin = SettingsActivity.parseTimeMinutes(patch.optString("dim_end"));
            if (endMin == null) return false;
        }
        SharedPreferences.Editor e = prefs.edit();
        final boolean[] changed = new boolean[]{false, false};
        if (patch.has("url")) {
            String u = patch.optString("url").trim();
            if (u.isEmpty()) return false;
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://" + u;
            e.putString(SettingsActivity.KEY_URL, u);
            changed[0] = true;
        }
        if (patch.has("bg_mode")) {
            String m = patch.optString("bg_mode");
            if (!SettingsActivity.BG_AUTO.equals(m) && !SettingsActivity.BG_MANUAL.equals(m)) return false;
            e.putString(SettingsActivity.KEY_BG_MODE, m);
            changed[1] = true;
        }
        if (patch.has("bg_hex")) {
            String norm = SettingsActivity.normalizeHex(patch.optString("bg_hex"));
            if (norm == null) return false;
            e.putString(SettingsActivity.KEY_BG_HEX, norm);
            changed[1] = true;
        }
        if (patch.has("keep_screen_on")) e.putBoolean(SettingsActivity.KEY_KEEP_SCREEN_ON, patch.optBoolean("keep_screen_on"));
        if (patch.has("hide_menus")) { e.putBoolean(SettingsActivity.KEY_HIDE_MENUS, patch.optBoolean("hide_menus")); changed[1] = true; }
        if (patch.has("center_content")) { e.putBoolean(SettingsActivity.KEY_CENTER, patch.optBoolean("center_content")); changed[1] = true; }
        if (patch.has("allow_media")) e.putBoolean(SettingsActivity.KEY_ALLOW_MEDIA, patch.optBoolean("allow_media"));
        if (patch.has("debug_webview")) e.putBoolean(SettingsActivity.KEY_DEBUG, patch.optBoolean("debug_webview"));
        if (patch.has("reload_minutes")) e.putInt(SettingsActivity.KEY_RELOAD_MINUTES, Math.max(0, patch.optInt("reload_minutes", 0)));
        if (patch.has("text_scale")) {
            int v = patch.optInt("text_scale", 140);
            if (v < 50) v = 50;
            if (v > 300) v = 300;
            e.putInt(SettingsActivity.KEY_TEXT_SCALE, v);
            changed[1] = true;
        }
        if (patch.has("dim_enabled")) e.putBoolean(SettingsActivity.KEY_DIM_ENABLED, patch.optBoolean("dim_enabled"));
        if (startMin != null) e.putString(SettingsActivity.KEY_DIM_START, SettingsActivity.formatMinutes(startMin));
        if (endMin != null) e.putString(SettingsActivity.KEY_DIM_END, SettingsActivity.formatMinutes(endMin));
        if (patch.has("dim_pct")) {
            int v = patch.optInt("dim_pct", 20);
            if (v < 0) v = 0;
            if (v > 99) v = 99;
            e.putInt(SettingsActivity.KEY_DIM_PCT, v);
        }
        if (patch.has("awake_seconds")) {
            int v = patch.optInt("awake_seconds", 30);
            if (v < 1) v = 1;
            if (v > 3600) v = 3600;
            e.putInt(SettingsActivity.KEY_AWAKE_SECONDS, v);
        }
        if (patch.has("api_token")) e.putString(SettingsActivity.KEY_API_TOKEN, patch.optString("api_token").trim());
        if (patch.has("cam_mode")) {
            String m = patch.optString("cam_mode").trim().toLowerCase();
            if (!SettingsActivity.CAM_MODE_OFF.equals(m) && !SettingsActivity.CAM_MODE_WEBRTC.equals(m)
                    && !SettingsActivity.CAM_MODE_SNAPSHOT.equals(m)
                    && !SettingsActivity.CAM_MODE_BIRDSEYE.equals(m)
                    && !SettingsActivity.CAM_MODE_NATIVE.equals(m)) return false;
            e.putString(SettingsActivity.KEY_CAM_MODE, m);
            changed[0] = true;
        }
        if (patch.has("frigate_url")) {
            String f = patch.optString("frigate_url").trim();
            if (!f.isEmpty() && !f.startsWith("http://") && !f.startsWith("https://")) f = "http://" + f;
            e.putString(SettingsActivity.KEY_FRIGATE_URL, f);
            changed[0] = true;
        }
        if (patch.has("cameras")) {
            e.putString(SettingsActivity.KEY_CAMERAS, patch.optString("cameras").trim());
            changed[0] = true;
        }
        if (patch.has("cache_mode")) {
            String m = patch.optString("cache_mode").trim().toLowerCase();
            if (!SettingsActivity.CACHE_DEFAULT.equals(m)
                    && !SettingsActivity.CACHE_NO_CACHE.equals(m)
                    && !SettingsActivity.CACHE_ELSE_NETWORK.equals(m)) return false;
            e.putString(SettingsActivity.KEY_CACHE_MODE, m);
            changed[1] = true;
        }
        if (patch.has("api_enabled")) {
            e.putBoolean(SettingsActivity.KEY_API_ENABLED, patch.optBoolean("api_enabled", true));
            changed[1] = true;
        }
        if (patch.has("custom_js")) {
            String v = patch.optString("custom_js");
            if (v == null) v = "";
            if (v.length() > 32768) return false;
            e.putString(SettingsActivity.KEY_CUSTOM_JS, v);
            changed[1] = true;
        }
        e.apply();
        handler.post(new Runnable() {
            @Override public void run() {
                applyInitialBackground();
                if (webView != null) webView.setBackgroundColor(currentBackgroundColor());
                applyKeepScreenOn();
                evaluateDim();
                applyApiEnabled();
                if (changed[0]) {
                    currentUrl = prefs.getString(SettingsActivity.KEY_URL, "");
                    String eu = effectiveUrl();
                    if (webView != null && eu != null && !eu.isEmpty()) webView.loadUrl(eu);
                    if (isNativeMode()) {
                        if (NativeCamActivity.instance == null) {
                            nativeLaunched = true;
                            startActivity(new Intent(MainActivity.this, NativeCamActivity.class));
                        }
                    } else if (NativeCamActivity.instance != null) {
                        NativeCamActivity.instance.finish();
                    }
                } else if (changed[1] && webView != null) {
                    webView.getSettings().setCacheMode(cacheModeFromPref());
                    webView.reload();
                }
            }
        });
        return true;
    }

    @Override
    public void reloadPage() {
        handler.post(new Runnable() {
            @Override public void run() {
                if (webView != null) webView.reload();
            }
        });
    }

    @Override
    public JSONObject getStatus() {
        JSONObject o = new JSONObject();
        try {
            o.put("package", "com.frameo.hakiosk");
            o.put("version", "2.44");
            o.put("cam_mode", prefs.getString(SettingsActivity.KEY_CAM_MODE, SettingsActivity.CAM_MODE_OFF));
            o.put("loaded_url", loadedUrl);
            o.put("saved_url", prefs.getString(SettingsActivity.KEY_URL, ""));
            o.put("brightness", appliedBrightness);
            o.put("dimmed_now", isDimmedNow());
            o.put("in_dim_window", isInDimWindow(System.currentTimeMillis()));
            o.put("api_port", MiniServer.PORT);
        } catch (Exception ignored) {
        }
        return o;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE);
        // Start the LAN server first so the web setup page is reachable
        // even on first run (no dashboard URL saved yet).
        if (prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true)) {
            miniServer = new MiniServer(this);
            miniServer.start();
        }
        handler.post(dimCheckRunnable);
        try {
            registerReceiver(downloadReceiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
            registerReceiver(installResultReceiver, new IntentFilter(UpdateChecker.ACTION_INSTALL_RESULT));
        } catch (Exception ignored) {
        }
        showSetupPage = getIntent() != null && getIntent().getBooleanExtra("show_setup", false);
        boolean forceUpdateCheck = getIntent() != null
                && getIntent().getBooleanExtra("force_update_check", false);
        scheduleUpdateCheck(forceUpdateCheck);
        String url = prefs.getString(SettingsActivity.KEY_URL, "").trim();
        currentUrl = url;
        if (url.isEmpty() && !prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true)) {
            // No dashboard URL and web setup is unavailable (API off):
            // fall back to the native settings form.
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
            return;
        }

        root = new FrameLayout(this);
        applyInitialBackground();

        webView = new WebView(this);
        webView.setBackgroundColor(currentBackgroundColor());
        configureWebView();

        errorView = new TextView(this);
        errorView.setTextColor(Color.WHITE);
        errorView.setTextSize(18);
        errorView.setGravity(android.view.Gravity.CENTER);
        errorView.setPadding(48, 48, 48, 48);
        errorView.setVisibility(View.GONE);

        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(errorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlayView = new View(this);
        overlayView.setBackgroundColor(Color.TRANSPARENT);
        overlayView.setClickable(false);
        overlayView.setFocusable(false);
        overlayView.setVisibility(View.GONE);
        root.addView(overlayView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        webView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });

        applyKeepScreenOn();
        immersive();
        if (isNativeMode()) {
            nativeLaunched = true;
            startActivity(new Intent(this, NativeCamActivity.class));
        } else if ((showSetupPage || url.isEmpty())
                && prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true)) {
            webView.loadUrl(setupPageUrl());
        } else {
            if (isNetworkConnected()) {
                Log.d("HaKiosk", "network up at launch, loading");
                webView.loadUrl(effectiveUrl());
            } else {
                // e.g. launched at boot before WiFi associates: show a
                // waiting message instead of Chromium's error page, and
                // load as soon as a network appears (15s fallback + the
                // load-error retry loop cover edge cases).
                Log.d("HaKiosk", "network down at launch, waiting for connectivity");
                waitingForNetwork = true;
                if (errorView != null) {
                    errorView.setText("Waiting for network connection...\nLong-press for settings.");
                    errorView.setVisibility(View.VISIBLE);
                }
                if (webView != null) webView.setVisibility(View.GONE);
                registerNetworkCallbackOnce();
            }
            schedulePeriodicReload();
        }
    }

    private int cacheModeFromPref() {
        String m = prefs.getString(SettingsActivity.KEY_CACHE_MODE, SettingsActivity.CACHE_DEFAULT);
        if (SettingsActivity.CACHE_NO_CACHE.equals(m)) return WebSettings.LOAD_NO_CACHE;
        if (SettingsActivity.CACHE_ELSE_NETWORK.equals(m)) return WebSettings.LOAD_CACHE_ELSE_NETWORK;
        return WebSettings.LOAD_DEFAULT;
    }

    private void configureWebView() {
        WebView.setWebContentsDebuggingEnabled(prefs.getBoolean("debug_webview", false));
        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void setBackground(final String css) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Integer color = parseCssColor(css);
                        if (color == null) return;
                        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color)
                                + 0.114 * Color.blue(color);
                        if (lum > 120) return;
                        String hex = String.format("#%06X", color & 0xFFFFFF);
                        if (!hex.equals(prefs.getString(SettingsActivity.KEY_BG_DETECTED, ""))) {
                            prefs.edit().putString(SettingsActivity.KEY_BG_DETECTED, hex).apply();
                            applyBackgroundColor(color);
                        }
                    }
                });
            }
        }, "HaKioskBridge");
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setLoadsImagesAutomatically(true);
        ws.setCacheMode(cacheModeFromPref());
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setSupportZoom(true);
        ws.setSupportMultipleWindows(false);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                loadErrorThisLoad = false;
                if (!loadFailed) {
                    if (errorView != null) errorView.setVisibility(View.GONE);
                    if (webView != null) webView.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                loadedUrl = url != null ? url : "";
                if (loadErrorThisLoad) {
                    // Chromium fires onPageFinished for its own error page too.
                    // Keep the failed state (and the scheduled retry) instead
                    // of clearing it and stranding the user on the error page
                    // (e.g. the app launching at boot before WiFi is up).
                    loadFailed = true;
                    if (errorView != null) errorView.setVisibility(View.VISIBLE);
                    if (webView != null) webView.setVisibility(View.GONE);
                    handler.removeCallbacks(retryRunnable);
                    handler.postDelayed(retryRunnable, 5000);
                    return;
                }
                loadFailed = false;
                if (errorView != null) errorView.setVisibility(View.GONE);
                if (webView != null) webView.setVisibility(View.VISIBLE);
                detectBackground(view);
                applyKioskJs(view);
                checkLoginRetry(view);
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (webView != null) detectBackground(webView);
                    }
                }, 4000);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    loadFailed = true;
                    loadErrorThisLoad = true;
                    if (errorView != null) {
                        errorView.setText("Cannot load Home Assistant.\nRetrying automatically.\nLong-press for settings.");
                        errorView.setVisibility(View.VISIBLE);
                    }
                    if (webView != null) webView.setVisibility(View.GONE);
                    handler.removeCallbacks(retryRunnable);
                    handler.postDelayed(retryRunnable, 5000);
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                webView.setVisibility(View.GONE);
                root.addView(customView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }

            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> callback,
                                              FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                if (prefs.getBoolean(SettingsActivity.KEY_ALLOW_MEDIA, false)) {
                    request.grant(request.getResources());
                } else {
                    request.deny();
                }
            }

        });
    }

    private void hideCustomView() {
        if (customView != null) {
            root.removeView(customView);
            customView = null;
        }
        if (customCallback != null) {
            customCallback.onCustomViewHidden();
            customCallback = null;
        }
        if (webView != null) webView.setVisibility(View.VISIBLE);
    }

    private int currentBackgroundColor() {
        boolean manual = SettingsActivity.BG_MANUAL.equals(
                prefs.getString(SettingsActivity.KEY_BG_MODE, SettingsActivity.BG_AUTO));
        String value = manual
                ? prefs.getString(SettingsActivity.KEY_BG_HEX, "#282A28")
                : prefs.getString(SettingsActivity.KEY_BG_DETECTED, "#282A28");
        Integer color = parseCssColor(value);
        return color != null ? color : Color.parseColor("#282A28");
    }

    private void applyInitialBackground() {
        int color = currentBackgroundColor();
        getWindow().setBackgroundDrawable(new ColorDrawable(color));
        if (root != null) root.setBackgroundColor(color);
    }

    private void applyBackgroundColor(int color) {
        getWindow().setBackgroundDrawable(new ColorDrawable(color));
        if (root != null) root.setBackgroundColor(color);
        if (webView != null) webView.setBackgroundColor(color);
        if (errorView != null) errorView.setBackgroundColor(color);
    }

    private void detectBackground(final WebView view) {
        if (cameraModeOn()) return;
        if (!SettingsActivity.BG_AUTO.equals(
                prefs.getString(SettingsActivity.KEY_BG_MODE, SettingsActivity.BG_AUTO))) {
            return;
        }
        try {
            view.evaluateJavascript(JS_DETECT_BG, new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String result) {
                    if (result == null) return;
                    String value = result.trim();
                    if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    Integer color = parseCssColor(value);
                    if (color != null && (0.299 * Color.red(color)
                            + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) <= 120) {
                        prefs.edit().putString(SettingsActivity.KEY_BG_DETECTED,
                                String.format("#%06X", color & 0xFFFFFF)).apply();
                        applyBackgroundColor(color);
                    }
                }
            });
        } catch (Exception ignored) {
        }
    }

    static Integer parseCssColor(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        try {
            if (s.startsWith("#")) {
                return Color.parseColor(s);
            }
            if (s.startsWith("rgb")) {
                String inner = s.substring(s.indexOf('(') + 1, s.indexOf(')'));
                String[] parts = inner.split(",");
                if (parts.length < 3) return null;
                if (parts.length >= 4 && Float.parseFloat(parts[3].trim()) <= 0f) return null;
                int r = Integer.parseInt(parts[0].trim());
                int g = Integer.parseInt(parts[1].trim());
                int b = Integer.parseInt(parts[2].trim());
                return Color.rgb(r, g, b);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private boolean cameraModeOn() {
        String m = prefs.getString(SettingsActivity.KEY_CAM_MODE, SettingsActivity.CAM_MODE_OFF);
        return !SettingsActivity.CAM_MODE_OFF.equals(m);
    }

    private boolean isNativeMode() {
        return SettingsActivity.CAM_MODE_NATIVE.equals(
                prefs.getString(SettingsActivity.KEY_CAM_MODE, SettingsActivity.CAM_MODE_OFF));
    }

    private String setupPageUrl() {
        return "http://127.0.0.1:" + MiniServer.PORT + "/setup";
    }

    private String effectiveUrl() {
        String camMode = prefs.getString(SettingsActivity.KEY_CAM_MODE, SettingsActivity.CAM_MODE_OFF);
        if (prefs.getBoolean(SettingsActivity.KEY_API_ENABLED, true)
                && (SettingsActivity.CAM_MODE_WEBRTC.equals(camMode)
                || SettingsActivity.CAM_MODE_SNAPSHOT.equals(camMode)
                || SettingsActivity.CAM_MODE_BIRDSEYE.equals(camMode))) {
            return "http://127.0.0.1:" + MiniServer.PORT + "/cam";
        }
        if (currentUrl == null) return null;
        boolean hide = prefs.getBoolean(SettingsActivity.KEY_HIDE_MENUS, true);
        if (hide && !currentUrl.contains("kiosk")) {
            return currentUrl + (currentUrl.contains("?") ? "&kiosk" : "?kiosk");
        }
        return currentUrl;
    }

    private String buildKioskJs() {
        if (cameraModeOn()) return "";
        boolean hide = prefs.getBoolean(SettingsActivity.KEY_HIDE_MENUS, true);
        boolean center = prefs.getBoolean(SettingsActivity.KEY_CENTER, true);
        String customJs = prefs.getString(SettingsActivity.KEY_CUSTOM_JS, "");
        boolean hasCustom = customJs != null && !customJs.trim().isEmpty();
        if (!hide && !center && !hasCustom) return "";
        int textScale = prefs.getInt(SettingsActivity.KEY_TEXT_SCALE, 140);
        String body = hasCustom ? customJs : JS_KIOSK_BODY;
        return "(function(){try{var HIDE=" + hide + ",CENTER=" + center + ",TEXT_SCALE=" + textScale + ";"
                + body + "}catch(e){}})()";
    }

    private void applyKioskJs(WebView view) {
        String js = buildKioskJs();
        if (!js.isEmpty()) {
            try {
                view.evaluateJavascript(js, null);
            } catch (Exception ignored) {
            }
        }
    }

    private void checkLoginRetry(final WebView view) {
        if (cameraModeOn()) return;
        try {
            view.evaluateJavascript(
                    "(function(){try{var t=localStorage.getItem('hassTokens');"
                    + "var login=!!document.querySelector('ha-auth-flow')"
                    + "||location.pathname.indexOf('/auth/')>=0;"
                    + "return login?(t?'LOGIN_WITH_TOKEN':'LOGIN_NO_TOKEN'):'OK';}"
                    + "catch(e){return 'ERR';}})()",
                    new ValueCallback<String>() {
                        @Override
                        public void onReceiveValue(String result) {
                            if (result == null) return;
                            if (result.contains("\"OK\"")) {
                                loginRetryCount = 0;
                                return;
                            }
                            if (!result.contains("LOGIN_WITH_TOKEN")) return;
                            long now = System.currentTimeMillis();
                            if (loginRetryCount >= 3 || now - lastLoginRetryAt < 15000) return;
                            loginRetryCount++;
                            lastLoginRetryAt = now;
                            handler.postDelayed(new Runnable() {
                                @Override public void run() {
                                    if (webView != null) webView.reload();
                                }
                            }, 8000);
                        }
                    });
        } catch (Exception ignored) {
        }
    }

    private void schedulePeriodicReload() {
        if (reloadScheduled) return;
        int minutes = prefs.getInt(SettingsActivity.KEY_RELOAD_MINUTES, 0);
        if (minutes <= 0) return;
        reloadScheduled = true;
        handler.postDelayed(periodicReloadRunnable, minutes * 60L * 1000L);
    }

    private void applyKeepScreenOn() {
        if (prefs.getBoolean(SettingsActivity.KEY_KEEP_SCREEN_ON, true)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void immersive() {
        int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (NativeCamActivity.instance != null) nativeWasShowing = true;
        try {
            CookieManager.getInstance().flush();
        } catch (Exception ignored) {
        }
        if (webView != null) webView.onPause();
    }

    private void scheduleUpdateCheck(final boolean force) {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                long now = System.currentTimeMillis();
                long last = prefs.getLong(SettingsActivity.KEY_LAST_UPDATE_CHECK, 0L);
                if (!force && last > 0 && now - last < 24L * 60 * 60 * 1000) return;
                UpdateChecker.checkAsync(MainActivity.this, force, new UpdateChecker.Listener() {
                    @Override public void onResult(String tag, String name, String body, String apkUrl) {
                        prefs.edit().putLong(SettingsActivity.KEY_LAST_UPDATE_CHECK,
                                System.currentTimeMillis()).apply();
                        if (tag == null || apkUrl == null) return;
                        String dismissed = prefs.getString(SettingsActivity.KEY_DISMISSED_UPDATE, "");
                        if (tag.equals(dismissed)) return;
                        if (NativeCamActivity.instance != null) return;
                        showUpdateDialog(tag, name, body, apkUrl);
                    }
                });
            }
        }, 6000);
    }

    private void showUpdateDialog(final String tag, String name, String body, final String apkUrl) {
        try {
            String msg = body == null ? "" : body.trim();
            if (msg.length() > 1500) msg = msg.substring(0, 1500) + "...";
            boolean unknownSourcesOff = false;
            try {
                unknownSourcesOff = Settings.Global.getInt(getContentResolver(),
                        "install_nonmarket_apps", 0) == 0;
            } catch (Exception ignored) {
            }
            if (unknownSourcesOff) {
                msg += "\n\nNote: if installing is blocked, enable \"Unknown sources\" "
                        + "in Android Settings > Security first.";
            }
            new AlertDialog.Builder(this)
                    .setTitle(name + " available")
                    .setMessage(msg.isEmpty() ? "A new HA Kiosk release is available." : msg)
                    .setPositiveButton("Download and install", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialog, int which) {
                            try {
                                pendingDownloadId = UpdateChecker.downloadUpdate(MainActivity.this, apkUrl);
                                downloadPollAttempts = 0;
                                handler.post(downloadPollRunnable);
                            } catch (Exception ignored) {
                                pendingDownloadId = -1L;
                            }
                        }
                    })
                    .setNegativeButton("Later", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialog, int which) {
                            prefs.edit().putString(SettingsActivity.KEY_DISMISSED_UPDATE, tag).apply();
                        }
                    })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface dialog) {
                            prefs.edit().putString(SettingsActivity.KEY_DISMISSED_UPDATE, tag).apply();
                        }
                    })
                    .show();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra("show_setup", false) && webView != null) {
            showSetupPage = true;
            webView.loadUrl(setupPageUrl());
        } else if (intent != null && intent.getBooleanExtra("force_update_check", false)) {
            scheduleUpdateCheck(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nativeWasShowing && NativeCamActivity.instance == null && isNativeMode()) {
            // User backed out of the native camera viewer: exit the task so
            // Home relaunches cleanly instead of showing a blank WebView.
            finish();
            return;
        }
        nativeWasShowing = false;
        if (nativeLaunched && !isNativeMode()) {
            // Returning from the native viewer: reload in the foreground so
            // the kiosk JS injection runs against a visible, live page
            // (a load that finished while paused can miss its window).
            nativeLaunched = false;
            String eu2 = effectiveUrl();
            if (webView != null && eu2 != null && !eu2.isEmpty()) webView.loadUrl(eu2);
        }
        if (webView != null) webView.onResume();
        evaluateDim();
        String savedUrl = prefs.getString(SettingsActivity.KEY_URL, "").trim();
        if (!savedUrl.isEmpty() && !savedUrl.equals(currentUrl)) {
            currentUrl = savedUrl;
            loadFailed = false;
            if (webView != null) webView.loadUrl(effectiveUrl());
        }
        applyInitialBackground();
        if (webView != null) webView.setBackgroundColor(currentBackgroundColor());
        applyKeepScreenOn();
        immersive();
        schedulePeriodicReload();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            openSettings();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (customView != null) {
                hideCustomView();
                return true;
            }
            if (webView != null && webView.canGoBack()) {
                webView.goBack();
                return true;
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(results);
            fileCallback = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (miniServer != null) miniServer.stop();
        unregisterNetworkCallbackOnce();
        try {
            unregisterReceiver(downloadReceiver);
            unregisterReceiver(installResultReceiver);
        } catch (Exception ignored) {
        }
        handler.removeCallbacks(dimCheckRunnable);
        handler.removeCallbacks(redimRunnable);
        handler.removeCallbacks(retryRunnable);
        handler.removeCallbacks(downloadPollRunnable);
        handler.removeCallbacks(periodicReloadRunnable);
        reloadScheduled = false;
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
