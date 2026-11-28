package com.example.broadcast;

import android.content.Context;
import android.media.tv.TvInputManager;
import android.media.tv.TvInputService;
import android.net.Uri;
import android.util.Log;
import android.view.Surface;

import iwedia.dtv.service.ServiceControl;
import iwedia.dtv.service.ServiceListener;
import iwedia.dtv.route.broadcast.BroadcastRouteControl;

import com.iwedia.dtv.A4TVStatus;
import com.iwedia.dtv.service.ServiceDescriptor;
import com.iwedia.dtv.service.ServiceListUpdateData;
import com.iwedia.dtv.service.ServiceStateChangeError;

public class BroadcastTvInputService extends TvInputService {
    private static final String TAG = "BroadcastTIS";

    @Override
    public void onCreate() {
        super.onCreate();
        ComediaManager.getInstance().init(this);
    }

    public static void syncChannels(android.content.Context context, ComediaManager comedia) {
        try {
            String inputId = android.media.tv.TvContract.buildInputId(
                    new android.content.ComponentName(context, BroadcastTvInputService.class));

            android.net.Uri channelsUri = android.media.tv.TvContract.buildChannelsUriForInput(inputId);
            context.getContentResolver().delete(channelsUri, null, null);

            int count = comedia.getServiceControl().getServiceListCount(0);
            for (int i = 0; i < count; i++) {
                try {
                    com.iwedia.dtv.service.ServiceDescriptor desc =
                            comedia.getServiceControl().getServiceDescriptor(0, i);

                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(android.media.tv.TvContract.Channels.COLUMN_INPUT_ID, inputId);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_DISPLAY_NUMBER, String.valueOf(i + 1));
                    values.put(android.media.tv.TvContract.Channels.COLUMN_DISPLAY_NAME,
                            desc != null ? desc.getName() : "Kanal " + (i + 1));
                    values.put(android.media.tv.TvContract.Channels.COLUMN_SERVICE_TYPE,
                            android.media.tv.TvContract.Channels.SERVICE_TYPE_AUDIO_VIDEO);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_TYPE,
                            android.media.tv.TvContract.Channels.TYPE_OTHER);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_ORIGINAL_NETWORK_ID,
                            desc != null ? desc.getNID() : 0);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_TRANSPORT_STREAM_ID,
                            desc != null ? desc.getTSID() : 0);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_SERVICE_ID,
                            desc != null ? desc.getServiceId() : i);
                    values.put(android.media.tv.TvContract.Channels.COLUMN_INTERNAL_PROVIDER_DATA,
                            String.valueOf(i).getBytes());

                    android.net.Uri result = context.getContentResolver().insert(
                            android.media.tv.TvContract.Channels.CONTENT_URI, values);

                    if (result != null) {
                        try {
                            String sql = "UPDATE channels SET browsable=1 WHERE input_id='" + inputId + "';";
                            Runtime.getRuntime().exec(new String[]{
                                    "sqlite3",
                                    "/data/data/com.android.providers.tv/databases/tv.db",
                                    sql
                            });
                            android.util.Log.d("BroadcastTIS", "Browsable SQL executed");
                        } catch (Exception e) {
                            android.util.Log.e("BroadcastTIS", "Browsable SQL failed: " + e.getMessage());
                        }
                        android.util.Log.d("BroadcastTIS", "Kanal upisan: " + result + " - " + (desc != null ? desc.getName() : i));
                    }
                } catch (Exception e) {
                    android.util.Log.e("BroadcastTIS", "Greska pri upisu kanala " + i, e);
                }
            }
            android.util.Log.d("BroadcastTIS", "Sync zavrsen: " + count + " kanala");
        } catch (Exception e) {
            android.util.Log.e("BroadcastTIS", "syncChannels greska", e);
        }
    }

    @Override
    public Session onCreateSession(String inputId) {
        return new BroadcastSession(this);
    }

    class BroadcastSession extends TvInputService.Session {

        private ComediaManager comedia;
        private int liveRouteId = -1;

        BroadcastSession(Context context) {
            super(context);
            comedia = ComediaManager.getInstance();
            comedia.init(context, () -> {
                try {
                    BroadcastRouteControl brc = comedia.getBroadcastRouteControl();
                    if (brc != null) {
                        com.iwedia.dtv.route.broadcast.routemanager.Routes routes = brc.getIpPrimaryRoute();
                        if (routes != null) {
                            liveRouteId = routes.getLiveRouteID();
                            Log.d(TAG, "Got live route from callback: " + liveRouteId);
                        }
                    }
                    comedia.getServiceControl().registerListener(serviceListener);
                } catch (Exception e) {
                    Log.e(TAG, "Session init failed: " + e.getMessage());
                }
            });

            if (comedia.isInitialized() && liveRouteId == -1) {
                try {
                    BroadcastRouteControl brc = comedia.getBroadcastRouteControl();
                    if (brc != null) {
                        com.iwedia.dtv.route.broadcast.routemanager.Routes routes = brc.getIpPrimaryRoute();
                        if (routes != null) {
                            liveRouteId = routes.getLiveRouteID();
                            Log.d(TAG, "Got live route immediately: " + liveRouteId);
                        }
                    }
                    comedia.getServiceControl().registerListener(serviceListener);
                } catch (Exception e) {
                    Log.e(TAG, "Immediate init failed: " + e.getMessage());
                }
            }
        }
        @Override
        public boolean onSetSurface(Surface surface) {
            Log.d(TAG, "onSetSurface");
            return true;
        }

        @Override
        public void onSetStreamVolume(float volume) {}

        @Override
        public boolean onTune(Uri channelUri) {
            Log.d(TAG, "onTune: " + channelUri);
            notifyVideoUnavailable(TvInputManager.VIDEO_UNAVAILABLE_REASON_TUNING);
            zapToChannel(channelUri);
            return true;
        }

        private void zapToChannel(Uri channelUri) {
            if (liveRouteId == -1) {
                Log.d(TAG, "Resetting Comedia for fresh init...");
                comedia.disconnect();
                try {
                    java.lang.reflect.Field f = ComediaManager.class.getDeclaredField("instance");
                    f.setAccessible(true);
                    f.set(null, null);
                } catch (Exception e) { Log.e(TAG, "Reset failed", e); }
                comedia = ComediaManager.getInstance();
            }

            if (!comedia.isInitialized()) {
                Log.d(TAG, "Comedia nije spreman, cekam...");
                comedia.init(getApplicationContext(), () -> {
                    try {
                        BroadcastRouteControl brc = comedia.getBroadcastRouteControl();
                        if (brc != null) {
                            com.iwedia.dtv.route.broadcast.routemanager.Routes routes = brc.getIpPrimaryRoute();
                            if (routes != null) {
                                liveRouteId = routes.getLiveRouteID();
                                Log.d(TAG, "Got live route after reset: " + liveRouteId);
                            }
                        }
                        comedia.getServiceControl().registerListener(serviceListener);
                    } catch (Exception e) {
                        Log.e(TAG, "Init after reset failed: " + e.getMessage());
                    }
                    zapToChannel(channelUri);
                });
                return;
            }
            if (liveRouteId == -1) {
                Log.e(TAG, "No live route available");
                notifyVideoUnavailable(TvInputManager.VIDEO_UNAVAILABLE_REASON_UNKNOWN);
                return;
            }

            try {
                ServiceControl sc = comedia.getServiceControl();

                android.database.Cursor cursor = getApplicationContext().getContentResolver().query(
                        channelUri,
                        new String[]{android.media.tv.TvContract.Channels.COLUMN_INTERNAL_PROVIDER_DATA},
                        null, null, null);

                if (cursor == null || !cursor.moveToFirst()) {
                    Log.e(TAG, "Channel not found: " + channelUri);
                    notifyVideoUnavailable(TvInputManager.VIDEO_UNAVAILABLE_REASON_UNKNOWN);
                    return;
                }

                byte[] providerData = cursor.getBlob(0);
                cursor.close();

                int serviceIndex = 0;
                if (providerData != null) {
                    try {
                        serviceIndex = Integer.parseInt(new String(providerData));
                    } catch (Exception e) {
                        Log.e(TAG, "serviceIndex parse error", e);
                    }
                }

                String[] urls = {
                        "file:///data/clear_0002.ts",
                        "file:///data/ch0.ts",
                        "file:///data/ch1.ts",
                        "file:///data/ch24.ts",
                        "file:///data/346_2.ts"
                };

                String tsUrl = (serviceIndex < urls.length) ? urls[serviceIndex] : urls[0];
                Log.d(TAG, "zapURL serviceIndex=" + serviceIndex + " url=" + tsUrl + " routeId=" + liveRouteId);

                //A4TVStatus result = sc.zapURL(liveRouteId, tsUrl);
                //Log.d(TAG, "zapURL result: " + result);

                A4TVStatus result = sc.startService(0, 0, serviceIndex);
                Log.d(TAG, "startService(0,0," + serviceIndex + ") result: " + result);

                if (result == A4TVStatus.SUCCESS) {
                    Log.d(TAG, "Notify video available");
                    notifyVideoAvailable();
                }

            } catch (Exception e) {
                Log.e(TAG, "Zap failed: " + e.getMessage());
                notifyVideoUnavailable(TvInputManager.VIDEO_UNAVAILABLE_REASON_UNKNOWN);
            }
        }

        private final ServiceListener serviceListener = new ServiceListener() {
            @Override
            public void safeToUnblank(int routeId) {
                Log.d(TAG, "safeToUnblank called! routeId=" + routeId);
                notifyVideoAvailable();
            }
            @Override
            public void channelChangeStatus(int routeId, boolean changed, ServiceStateChangeError error) {
                Log.d(TAG, "Channel change: " + changed);
            }
            @Override
            public void signalStatus(int routeId, boolean available) {
                Log.d(TAG, "Signal: " + available);
            }
            @Override
            public void serviceScrambledStatus(int routeId, boolean scrambled) {
                Log.d(TAG, "Scrambled: " + scrambled);
            }
            @Override
            public void serviceStopped(int routeId, boolean stopped, ServiceStateChangeError error) {
                Log.d(TAG, "Service stopped");
            }
            @Override
            public void updateServiceList(ServiceListUpdateData data) {}
            @Override
            public void onCaAlternativePresent(int routeId, int a, int b) {}
            @Override
            public void specialServiceEnded() {}
        };

        @Override
        public void onRelease() {
            try {
                comedia.getServiceControl().unregisterListener(serviceListener);
                if (liveRouteId != -1)
                    comedia.getServiceControl().stopService(liveRouteId);
            } catch (Exception e) {
                Log.e(TAG, "Release failed", e);
            }
        }

        @Override
        public void onSetCaptionEnabled(boolean enabled) {}
    }
}