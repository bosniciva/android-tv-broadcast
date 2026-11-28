package com.example.broadcast;

import android.content.Context;
import android.util.Log;
import com.iwedia.dtv.IDTVManager;
import iwedia.dtv.DtvContext;
import iwedia.dtv.scan.ScanControl;
import iwedia.dtv.service.ServiceControl;
import iwedia.dtv.route.broadcast.BroadcastRouteControl;
import iwedia.dtv.epg.EpgControl;
import iwedia.dtv.comediaroutemanager.ComediaRouteManagerControl;

public class ComediaManager {

    private static final String TAG = "ComediaManager";
    private static ComediaManager instance;

    public interface OnDtvReadyListener {
        void onReady();
    }

    private DtvContext dtvContext;
    private IDTVManager dtvManager;
    private ScanControl scanControl;
    private ServiceControl serviceControl;
    private BroadcastRouteControl broadcastRouteControl;
    private EpgControl epgControl;
    private ComediaRouteManagerControl routeManagerControl;
    private boolean initialized = false;
    private OnDtvReadyListener pendingListener;

    private ComediaManager() {}

    public static ComediaManager getInstance() {
        if (instance == null)
            instance = new ComediaManager();
        return instance;
    }

    public boolean init(Context context, OnDtvReadyListener listener) {
        if (dtvContext != null) {
            if (initialized && listener != null) {
                listener.onReady();
            } else if (!initialized && listener != null) {
                pendingListener = listener;
            }
            return true;
        }
        try {
            dtvContext = new DtvContext(context) {
                @Override
                protected void onDtvAvailable() {
                    if (initialized) return;
                    Log.d(TAG, "DTV available");
                    try {
                        dtvManager = dtvManager();
                        scanControl = new ScanControl(this);
                        serviceControl = new ServiceControl(this);
                        broadcastRouteControl = new BroadcastRouteControl(this);
                        epgControl = new EpgControl(this);
                        routeManagerControl = new ComediaRouteManagerControl(this);
                        initialized = true;
                        Log.d(TAG, "Comedia init OK");
                        if (listener != null)
                            listener.onReady();
                        if (pendingListener != null) {
                            pendingListener.onReady();
                            pendingListener = null;
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Controls init failed: " + e.getMessage());
                    }
                }
                @Override
                protected void onDtvUnavailable() {
                    Log.d(TAG, "DTV unavailable");
                    initialized = false;
                }
            };
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Comedia init failed: " + e.getMessage());
            return false;
        }
    }


    public boolean init(Context context) {
        return init(context, null);
    }

    public boolean isInitialized() { return initialized; }
    public IDTVManager getDtvManager() { return dtvManager; }
    public ScanControl getScanControl() { return scanControl; }
    public ServiceControl getServiceControl() { return serviceControl; }
    public BroadcastRouteControl getBroadcastRouteControl() { return broadcastRouteControl; }
    public EpgControl getEpgControl() { return epgControl; }
    public ComediaRouteManagerControl getRouteManagerControl() { return routeManagerControl; }

    public void disconnect() {
        if (dtvContext != null)
            dtvContext.disconnect();
    }
}